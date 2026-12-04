package com.dynatech2012.kamleonuserapp.application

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
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import timber.log.Timber

@HiltAndroidApp
class MyApplication: Application() {

    @Inject lateinit var networkMonitor: NetworkMonitor

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Analytics.configurationChanged(this)
    }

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
        })
        Analytics.init(this)
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }

        FirebaseCrashlytics.getInstance().apply {
            setCustomKey("package_name", packageName)
            setCustomKey("version_code", versionCode)
            setCustomKey("version_name", packageInfo.versionName ?: getString(R.string.app_version))
            setCustomKey("app_version", getString(R.string.app_version))
        }
    }
}
