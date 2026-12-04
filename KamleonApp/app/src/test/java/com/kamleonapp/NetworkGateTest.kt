package com.kamleonapp

import com.dynatech2012.kamleonuserapp.diagnostics.Operation
import com.dynatech2012.kamleonuserapp.network.CallKind
import com.dynatech2012.kamleonuserapp.network.NetworkGate
import com.dynatech2012.kamleonuserapp.network.NetworkStatus
import com.dynatech2012.kamleonuserapp.network.NetworkTimeoutException
import com.dynatech2012.kamleonuserapp.network.NetworkUnavailableException
import com.dynatech2012.kamleonuserapp.repositories.Response
import com.dynatech2012.kamleonuserapp.repositories.ResponseNullable
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import timber.log.Timber

@OptIn(ExperimentalCoroutinesApi::class)
class NetworkGateTest {
    private val monitor = FakeNetworkMonitor()
    private val gate = NetworkGate(monitor)

    @After fun uproot() = Timber.uprootAll()

    @Test fun defaultTimeoutsComeFromTheCallKind() {
        assertEquals(10_000L, CallKind.Read.defaultTimeoutMs)
        assertEquals(15_000L, CallKind.Action.defaultTimeoutMs)
    }

    @Test fun offlineFailsAtOnceWithoutCallingEvenForReads() = runTest {
        monitor.set(NetworkStatus.Offline)
        CallKind.entries.forEach { kind ->
            var calls = 0
            val result = gate.safeCall(Operation.QrLink, kind) { calls++; 1 }
            assertTrue(kind.name, result is Response.Failure && result.exception is NetworkUnavailableException)
            assertEquals(kind.name, 0, calls)
        }
    }

    @Test fun anExplicitRetryCallsEvenWhenTheMonitorSaysOffline() = runTest {
        // A false Offline (VPN, captive portal) must never stop the user from trying for real.
        monitor.set(NetworkStatus.Offline)
        var calls = 0
        val result = gate.safeCall(Operation.QrLink, CallKind.Read, trustMonitor = false) { calls++; 7 }
        assertEquals(Response.Success(7), result)
        assertEquals(1, calls)
    }

    @Test fun onlineReturnsTheValue() = runTest {
        assertEquals(Response.Success("ok"), gate.safeCall(Operation.QrLink, CallKind.Action) { "ok" })
    }

    @Test fun aThrownExceptionComesBackAsAFailureOfTheSameKind() = runTest {
        // Coroutines may hand back a copy of the exception (stack trace recovery): compare type and message.
        val result = gate.safeCall<Int>(Operation.QrLink, CallKind.Read) { throw IOException("x") }
        assertTrue(result is Response.Failure)
        val failure = (result as Response.Failure).exception
        assertTrue(failure is IOException)
        assertEquals("x", failure.message)
    }

    @Test fun aCallThatNeverAnswersTimesOutAndTheNextCallStillWorks() = runTest {
        val hung = gate.safeCall(Operation.QrLink, CallKind.Action, timeoutMs = 50) { delay(5_000); 1 }
        assertTrue(hung is Response.Failure && hung.exception is NetworkTimeoutException)
        assertEquals(Response.Success(2), gate.safeCall(Operation.QrLink, CallKind.Action, timeoutMs = 50) { 2 })
    }

    @Test fun cancellingTheCallerIsNotAFailure() = runTest {
        var result: Response<Int>? = null
        val job = launch { result = gate.safeCall(Operation.QrLink, CallKind.Read) { delay(10_000); 1 } }
        runCurrent()
        job.cancelAndJoin()
        assertNull(result)
    }

    @Test fun aCancellationInsideTheCallIsRethrown() = runTest {
        try {
            gate.safeCall<Int>(Operation.QrLink, CallKind.Read) { throw CancellationException("stop") }
            fail("the cancellation must not become a failure")
        } catch (expected: CancellationException) {
            assertEquals("stop", expected.message)
        }
    }

    @Test fun theLogsHoldTheKindAndTheClassButNeverTheMessage() = runTest {
        val logs = mutableListOf<String>()
        Timber.plant(object : Timber.Tree() {
            override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
                logs += message + (t?.toString() ?: "")
            }
        })
        gate.safeCall<Int>(Operation.QrLink, CallKind.Action) { throw IOException("secret@mail.com") }
        val joined = logs.joinToString("\n")
        assertTrue(joined, "IOException" in joined)
        assertTrue(joined, "Action" in joined)
        assertTrue(joined, "secret@mail.com" !in joined)
    }

    @Test fun theNullableVariantFollowsTheSameRules() = runTest {
        assertEquals(ResponseNullable.Success<Nothing>(), gate.safeCallNullable(Operation.QrLink, CallKind.Action) { })
        monitor.set(NetworkStatus.Offline)
        val offline = gate.safeCallNullable(Operation.QrLink, CallKind.Action) { }
        assertTrue(offline is ResponseNullable.Failure && offline.exception is NetworkUnavailableException)
        monitor.set(NetworkStatus.Online)
        val failed = gate.safeCallNullable(Operation.QrLink, CallKind.Action) { throw IOException("x") }
        assertTrue(failed is ResponseNullable.Failure && failed.exception is IOException)
    }

    private class Ended : Exception("ended")

    @Test fun aFailureThatEndsTheSessionIsReportedOnce() = runTest {
        val reported = mutableListOf<Exception>()
        val watching = NetworkGate(monitor, onSessionEnded = { _, e -> reported += e }, endsSession = { it is Ended })
        val failure = Ended()
        val response = watching.safeCall(Operation.QrLink, CallKind.Read) { throw failure }
        assertEquals(listOf<Exception>(failure), reported)
        assertTrue(response is Response.Failure)
    }

    @Test fun otherFailuresAndNoNetworkAreNotASessionEnd() = runTest {
        val reported = mutableListOf<Exception>()
        val watching = NetworkGate(monitor, onSessionEnded = { _, e -> reported += e }, endsSession = { it is Ended })
        watching.safeCall(Operation.QrLink, CallKind.Action) { throw IOException("offline") }
        watching.safeCall(Operation.QrLink, CallKind.Action) { throw IllegalStateException("x") }
        monitor.set(NetworkStatus.Offline)
        watching.safeCall(Operation.QrLink, CallKind.Read) { "never" }
        assertTrue(reported.isEmpty())
    }

    private fun reporting(failed: MutableList<Pair<Operation, Exception>>, done: MutableList<Operation> = mutableListOf()) =
        NetworkGate(monitor, onCallFailed = { op, e -> failed += op to e }, onCallDone = { op, _ -> done += op })

    @Test fun aFailedCallIsReportedWithItsOperation() = runTest {
        val failed = mutableListOf<Pair<Operation, Exception>>()
        val e = Ended()
        reporting(failed).safeCall<Int>(Operation.QrLink, CallKind.Action) { throw e }
        assertEquals(listOf<Pair<Operation, Exception>>(Operation.QrLink to e), failed)
    }

    @Test fun aSkippedCallWithoutNetworkIsReportedToo() = runTest {
        val failed = mutableListOf<Pair<Operation, Exception>>()
        monitor.set(NetworkStatus.Offline)
        reporting(failed).safeCallNullable(Operation.ProfileRead, CallKind.Read) { }
        assertEquals(Operation.ProfileRead, failed.single().first)
        assertTrue(failed.single().second is NetworkUnavailableException)
    }

    @Test fun aTimedOutCallIsReported() = runTest {
        val failed = mutableListOf<Pair<Operation, Exception>>()
        reporting(failed).safeCall(Operation.MeasuresFetch, CallKind.Action, timeoutMs = 50) { delay(5_000); 1 }
        assertTrue(failed.single().second is NetworkTimeoutException)
    }

    @Test fun aCancelledCallIsNotReported() = runTest {
        val failed = mutableListOf<Pair<Operation, Exception>>()
        val gate = reporting(failed)
        val job = launch { gate.safeCall(Operation.QrLink, CallKind.Read) { delay(10_000); 1 } }
        runCurrent()
        job.cancelAndJoin()
        assertTrue(failed.isEmpty())
    }

    @Test fun aCallThatWorksIsNotReportedAsAFailure() = runTest {
        val failed = mutableListOf<Pair<Operation, Exception>>()
        val done = mutableListOf<Operation>()
        reporting(failed, done).safeCall(Operation.QrLink, CallKind.Action) { 1 }
        assertTrue(failed.isEmpty())
        assertEquals(listOf(Operation.QrLink), done)
    }

    /** One ended session is one report, not the call's and the session's. */
    @Test fun aFailureThatEndsTheSessionIsReportedOnlyAsThat() = runTest {
        val failed = mutableListOf<Operation>()
        val ended = mutableListOf<Operation>()
        val gate = NetworkGate(
            monitor, onSessionEnded = { op, _ -> ended += op }, endsSession = { it is Ended },
            onCallFailed = { op, _ -> failed += op }
        )
        gate.safeCall<Int>(Operation.ProfileRead, CallKind.Read) { throw Ended() }
        assertEquals(listOf(Operation.ProfileRead), ended)
        assertTrue(failed.isEmpty())
    }

    /** At the login there is no session yet: what fails is the sign-in, and it is told as one. */
    @Test fun aRefusedSignInIsReportedAsTheSignIn() = runTest {
        val failed = mutableListOf<Operation>()
        val ended = mutableListOf<Operation>()
        val gate = NetworkGate(
            monitor, onSessionEnded = { op, _ -> ended += op }, endsSession = { it is Ended },
            onCallFailed = { op, _ -> failed += op }
        )
        gate.safeCall<Int>(Operation.AuthSignIn, CallKind.Action) { throw Ended() }
        assertEquals(listOf(Operation.AuthSignIn), failed)
        // Telling of it would leave the watcher believing the next session already ended.
        assertTrue(ended.isEmpty())
    }

    @Test fun theSessionEndAlsoComesFromCallsThatReturnNothing() = runTest {
        val reported = mutableListOf<Exception>()
        val watching = NetworkGate(monitor, onSessionEnded = { _, e -> reported += e }, endsSession = { it is Ended })
        watching.safeCallNullable(Operation.QrLink, CallKind.Action) { throw Ended() }
        assertEquals(1, reported.size)
    }
}
