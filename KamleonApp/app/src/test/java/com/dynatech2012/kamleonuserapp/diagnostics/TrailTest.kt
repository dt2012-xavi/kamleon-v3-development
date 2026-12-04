package com.dynatech2012.kamleonuserapp.diagnostics

import com.dynatech2012.kamleonuserapp.analytics.Analytics
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TrailTest {
    private val seen = mutableListOf<String>()
    private val original = Analytics.trail

    @Before fun start() {
        Analytics.reset()
        Analytics.trail = { name, _ -> seen += name }
    }

    @After fun stop() {
        Analytics.reset()
        Analytics.trail = original
    }

    @Test fun identifiersNeverReachTheTrail() {
        val props = mapOf<String, Any>("invitationID" to "x", "organizationID" to "y", "flowInstanceId" to "z", "flow" to "signin")
        assertEquals(mapOf<String, Any>("flow" to "signin"), trailPropsOf(props))
    }

    @Test fun eventsAreCopiedWithoutAMixpanelToken() {
        Analytics.track("Login Attempted")
        assertEquals(listOf("Login Attempted"), seen)
    }

    @Test fun anExcludedAccountLeavesNoTrail() {
        Analytics.accountEntered("a@devices.kamleon.com")
        Analytics.track("Login Attempted")
        assertTrue(seen.isEmpty())
    }
}
