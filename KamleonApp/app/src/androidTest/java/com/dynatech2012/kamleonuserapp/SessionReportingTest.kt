package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.diagnostics.Operation
import com.dynatech2012.kamleonuserapp.network.SessionWatcher
import org.junit.Assert.assertEquals
import org.junit.Test

/** A session the server ended is reported once, however many calls it makes fail. */
class SessionReportingTest {
    private val reported = mutableListOf<Exception>()
    private val watcher = SessionWatcher(onEnded = { _, e -> reported += e })

    @Test fun theEndedSessionIsReportedOnce() {
        watcher.report(Operation.ProfileRead, IllegalStateException())
        watcher.report(Operation.ProfileRead, IllegalStateException())
        assertEquals(1, reported.size)
    }

    @Test fun afterResetItIsReportedAgain() {
        watcher.report(Operation.ProfileRead, IllegalStateException())
        watcher.reset()
        watcher.report(Operation.ProfileRead, IllegalStateException())
        assertEquals(2, reported.size)
    }
}
