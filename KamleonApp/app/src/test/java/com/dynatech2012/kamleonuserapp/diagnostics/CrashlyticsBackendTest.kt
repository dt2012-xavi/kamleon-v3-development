package com.dynatech2012.kamleonuserapp.diagnostics

import org.junit.After
import org.junit.Test

class CrashlyticsBackendTest {
    @After fun stop() = Diagnostics.resetForTest()

    @Test fun aCrashlyticsThatCannotBeCreatedStopsNothing() {
        Diagnostics.resetForTest()
        Diagnostics.init(CrashlyticsBackend { error("down") }) { true }
        Diagnostics.trail("x")
        Diagnostics.key(DiagKey.Screen, "home")
        Diagnostics.failure(Operation.QrLink, IllegalStateException())
    }
}
