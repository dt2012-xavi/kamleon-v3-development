package com.dynatech2012.kamleonuserapp.diagnostics

import com.dynatech2012.kamleonuserapp.repositories.MissingAverageException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DiagnosticsTest {
    private val fake = FakeBackend()
    private var online = true

    @Before fun start() {
        Diagnostics.resetForTest()
        Diagnostics.init(fake) { online }
    }

    @After fun stop() = Diagnostics.resetForTest()

    @Test fun aCapturedMessageNeverLeaves() {
        val e = IllegalStateException("no profile for ana@example.com", RuntimeException("users/AbC123"))
        Diagnostics.failure(Operation.ProfileRead, e)
        val sent = fake.everythingAsText()
        assertFalse(sent.contains("ana@example.com"))
        assertFalse(sent.contains("AbC123"))
        assertEquals("profile.read IllegalStateException none", fake.records.single().message)
        assertEquals("com.dynatech2012.kamleonuserapp.op.profile_read", fake.records.single().stackTrace[0].className)
    }

    /** Crashlytics blames the first frame of the app's own package and skips any other. */
    @Test fun theFirstFrameIsInTheAppPackageAndNamesTheOperation() {
        Diagnostics.failure(Operation.QrLink, IllegalStateException())
        Diagnostics.problem(Operation.InvitationsParse, Problem.UNAVAILABLE)
        val (failure, problem) = fake.records.map { it.stackTrace[0] }
        assertEquals("com.dynatech2012.kamleonuserapp.op.qr_link", failure.className)
        assertEquals("none", failure.methodName)
        assertEquals("com.dynatech2012.kamleonuserapp.op.invitations_parse", problem.className)
        assertEquals("UNAVAILABLE", problem.methodName)
    }

    @Test fun theSameFailureIsRecordedOnce() {
        repeat(20) { Diagnostics.failure(Operation.MeasuresFetch, IllegalStateException()) }
        assertEquals(1, fake.records.size)
        assertEquals("20", fake.keys["failures"])
        assertEquals("measures.fetch IllegalStateException none", fake.keys["last_failure"])
    }

    /** The trail holds 64 kB: a failure per camera frame must not push out what led to it. */
    @Test fun repeatsDoNotFloodTheTrail() {
        repeat(100) { Diagnostics.failure(Operation.QrRead, IllegalStateException()) }
        assertEquals(7, fake.lines.size)
        assertEquals("repeat 64 qr.read IllegalStateException none", fake.lines.last())
    }

    @Test fun readingTheAveragesOneByOneLeavesNoLines() {
        Diagnostics.call(Operation.MeasuresDaily, 5)
        Diagnostics.call(Operation.MeasuresMonthly, 5)
        Diagnostics.failure(Operation.MeasuresDaily, MissingAverageException())
        assertTrue(fake.lines.isEmpty())
    }

    /** Support matches a person's report by the code they were shown. */
    @Test fun theFailuresBehindAnErrorCodeCarryIt() {
        Diagnostics.key(DiagKey.ErrorCode, "KL-AND-101")
        Diagnostics.failure(Operation.ProfileRead, IllegalStateException())
        Diagnostics.failure(Operation.SessionEnded, IllegalArgumentException())
        assertEquals(listOf("KL-AND-110", "KL-AND-110"), fake.keysAtRecord.map { it["error_code"] })
    }

    @Test fun differentOperationsAreDifferentFailures() {
        Diagnostics.failure(Operation.MeasuresFetch, IllegalStateException())
        Diagnostics.failure(Operation.ProfileRead, IllegalStateException())
        assertEquals(2, fake.records.size)
    }

    @Test fun offlineFailuresOnlyLeaveATrail() {
        online = false
        Diagnostics.failure(Operation.ProfileRead, IOException())
        assertTrue(fake.records.isEmpty())
        assertTrue(fake.lines.any { it.contains("profile.read") })
    }

    @Test fun aDetailThatIsNotANumberBooleanOrEnumIsRedacted() {
        Diagnostics.problem(
            Operation.InvitationsParse, Problem.DOCUMENT_SKIPPED,
            mapOf(Detail.SOURCE to "ana@example.com", Detail.FAILED to 2)
        )
        assertFalse(fake.everythingAsText().contains("ana@example.com"))
        assertTrue(fake.everythingAsText().contains("failed=2"))
        assertEquals("invitations.parse DOCUMENT_SKIPPED", fake.records.single().message)
    }

    @Test fun theTrailAndTheKeysAreWritten() {
        Diagnostics.trail("page", mapOf("section" to "home"))
        Diagnostics.call(Operation.QrLink, 120)
        Diagnostics.key(DiagKey.Screen, "home")
        assertEquals(listOf("page section=home", "call qr.link ok 120ms"), fake.lines)
        assertEquals("home", fake.keys["screen"])
    }

    @Test fun nothingThrowsBeforeInitOrWhenTheBackendFails() {
        Diagnostics.resetForTest()
        Diagnostics.trail("x")
        Diagnostics.failure(Operation.QrLink, IllegalStateException())
        Diagnostics.init(object : CrashBackend {
            override fun log(line: String) = error("down")
            override fun setKey(name: String, value: String) = error("down")
            override fun record(error: Throwable, keys: Map<String, String>) = error("down")
        }) { error("down") }
        Diagnostics.trail("x")
        Diagnostics.key(DiagKey.Screen, "x")
        Diagnostics.failure(Operation.QrLink, IllegalStateException())
        Diagnostics.problem(Operation.QrLink, Problem.UNAVAILABLE)
    }

    @Test fun cancellationIsNotAFailure() {
        Diagnostics.failure(Operation.QrLink, CancellationException())
        assertTrue(fake.records.isEmpty())
        assertTrue(fake.lines.isEmpty())
    }
}
