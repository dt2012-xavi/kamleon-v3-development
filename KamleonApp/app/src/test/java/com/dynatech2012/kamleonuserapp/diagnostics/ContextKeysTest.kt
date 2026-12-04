package com.dynatech2012.kamleonuserapp.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Test

class ContextKeysTest {
    @Test fun contextSaysTheStateWithoutSayingWho() {
        val keys = contextKeys(
            signedIn = true, emailVerified = false, online = false, language = "cat", notifications = true, camera = false
        )
        assertEquals(
            mapOf(
                DiagKey.SignedIn to "true", DiagKey.EmailVerified to "false", DiagKey.Network to "offline",
                DiagKey.Language to "cat", DiagKey.Notifications to "true", DiagKey.CameraPermission to "false"
            ),
            keys
        )
    }
}
