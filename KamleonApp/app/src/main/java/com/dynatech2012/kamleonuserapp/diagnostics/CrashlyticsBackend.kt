package com.dynatech2012.kamleonuserapp.diagnostics

import com.google.firebase.crashlytics.CustomKeysAndValues
import com.google.firebase.crashlytics.FirebaseCrashlytics

/** Sends the reports to Firebase Crashlytics, which keeps the trail and the keys with each of them. */
class CrashlyticsBackend(private val crashlytics: FirebaseCrashlytics = FirebaseCrashlytics.getInstance()) : CrashBackend {
    override fun log(line: String) = crashlytics.log(line)

    override fun setKey(name: String, value: String) = crashlytics.setCustomKey(name, value)

    override fun record(error: Throwable, keys: Map<String, String>) {
        val values = CustomKeysAndValues.Builder()
        keys.forEach { (name, value) -> values.putString(name, value) }
        crashlytics.recordException(error, values.build())
    }
}
