package com.dynatech2012.kamleonuserapp

import android.content.pm.PackageManager
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Firebase Analytics is out: usage is Mixpanel's, errors are Crashlytics'. */
class NoUsageTrackingByGoogleTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun theAppDoesNotAskForTheAdvertisingIdOrTheInstallReferrer() {
        val requested = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
        val unwanted = requested.filter {
            it.endsWith(".AD_ID") || it.contains("ADSERVICES") || it.contains("INSTALL_REFERRER")
        }
        assertEquals(emptyList<String>(), unwanted)
    }

    @Test
    fun firebaseAnalyticsIsNotInTheApp() {
        assertThrows(ClassNotFoundException::class.java) {
            Class.forName("com.google.firebase.analytics.FirebaseAnalytics", false, context.classLoader)
        }
    }
}
