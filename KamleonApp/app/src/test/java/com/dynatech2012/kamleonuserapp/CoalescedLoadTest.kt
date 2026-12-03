package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.utils.CoalescedLoad
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoalescedLoadTest {

    private var started = 0
    private var gate = CompletableDeferred<Unit>()
    private val load = CoalescedLoad {
        started++
        gate.await()
    }

    @Test
    fun requestsDuringALoadRunItOnceMoreAfterwards() = runTest {
        repeat(3) { launch { load.request() } }
        runCurrent()
        assertEquals("never two at a time", 1, started)

        val first = gate
        gate = CompletableDeferred()
        first.complete(Unit)
        runCurrent()
        assertEquals("one more for everything asked meanwhile", 2, started)

        gate.complete(Unit)
        runCurrent()
        assertEquals(2, started)
    }

    @Test
    fun aRequestAfterALoadFinishedRunsAgain() = runTest {
        gate.complete(Unit)
        load.request()
        load.request()
        assertEquals(2, started)
    }

    @Test
    fun aFailedLoadDoesNotBlockTheNextOne() = runTest {
        var calls = 0
        val failing = CoalescedLoad { if (++calls == 1) error("boom") }
        runCatching { failing.request() }
        failing.request()
        assertEquals(2, calls)
    }
}
