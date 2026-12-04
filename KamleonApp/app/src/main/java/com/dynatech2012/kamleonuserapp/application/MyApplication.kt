package com.dynatech2012.kamleonuserapp.application

import kotlinx.coroutines.launch
import kotlinx.coroutines.MainScope
import com.google.firebase.auth.FirebaseAuth
import com.dynatech2012.kamleonuserapp.diagnostics.refreshContext
import com.dynatech2012.kamleonuserapp.diagnostics.DiagKey
import com.dynatech2012.kamleonuserapp.diagnostics.ForegroundTracker
import android.app.Application
import android.content.res.Configuration
import android.os.Build
import com.dynatech2012.kamleonuserapp.BuildConfig
import com.dynatech2012.kamleonuserapp.R
import com.dynatech2012.kamleonuserapp.analytics.Analytics
import com.dynatech2012.kamleonuserapp.diagnostics.CrashlyticsBackend
import com.dynatech2012.kamleonuserapp.diagnostics.Diagnostics
import com.dynatech2012.kamleonuserapp.network.NetworkMonitor
import com.dynatech2012.kamleonuserapp.service.NotificationService
import com.dynatech2012.kamleonuserapp.views.EnvironmentRibbon
import com.google.firebase.FirebaseApp
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import timber.log.Timber

@HiltAndroidApp
class MyApplication: Application() {

    @Inject lateinit var networkMonitor: NetworkMonitor

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Analytics.configurationChanged(this)
        updateContext()
    }

    private fun updateContext() = refreshContext(this, networkMonitor.isOnline)

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
        FirebaseApp.initializeApp(this)
        // First, so that whatever fails from here on is reported.
        Diagnostics.init(CrashlyticsBackend()) { networkMonitor.isOnline }
        // Before any push arrives, so Firebase's own notifications use it too.
        NotificationService.createChannel(this)
        EnvironmentRibbon.install(this)
        registerActivityLifecycleCallbacks(ForegroundTracker { inFront ->
            Diagnostics.trail(if (inFront) "app foreground" else "app background")
            // Permissions are changed in the system's settings, outside the app.
            if (inFront) updateContext()
        })
        Analytics.init(this)
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }

        Diagnostics.key(DiagKey.Environment, BuildConfig.ANALYTICS_ENVIRONMENT)
        Diagnostics.key(DiagKey.PackageName, packageName)
        Diagnostics.key(DiagKey.VersionCode, versionCode)
        Diagnostics.key(DiagKey.VersionName, packageInfo.versionName ?: getString(R.string.app_version))
        Diagnostics.key(DiagKey.AppVersion, getString(R.string.app_version))
        // The rest of the state changes while the app runs.
        FirebaseAuth.getInstance().addAuthStateListener { updateContext() }
        MainScope().launch { networkMonitor.status.collect { updateContext() } }
    }
}
