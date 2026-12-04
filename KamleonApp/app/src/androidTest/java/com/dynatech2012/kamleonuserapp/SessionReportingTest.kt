package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.network.SessionWatcher
import org.junit.Assert.assertEquals
import org.junit.Test

/** A session the server ended is reported once, however many calls it makes fail. */
class SessionReportingTest {
    private val reported = mutableListOf<Exception>()
    private val watcher = SessionWatcher(onEnded = { reported += it })

    @Test fun theEndedSessionIsReportedOnce() {
        watcher.report(IllegalStateException())
        watcher.report(IllegalStateException())
        assertEquals(1, reported.size)
    }

    @Test fun afterResetItIsReportedAgain() {
        watcher.report(IllegalStateException())
        watcher.reset()
        watcher.report(IllegalStateException())
        assertEquals(2, reported.size)
    }
}
