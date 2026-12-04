package com.dynatech2012.kamleonuserapp.diagnostics

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dynatech2012.kamleonuserapp.R
import com.google.firebase.auth.FirebaseAuth

/** The state of the app a report carries: what it could and could not do, never who was using it. */
internal fun contextKeys(
    signedIn: Boolean,
    emailVerified: Boolean,
    online: Boolean,
    language: String,
    notifications: Boolean,
    camera: Boolean
): Map<DiagKey, String> = mapOf(
    DiagKey.SignedIn to signedIn.toString(),
    DiagKey.EmailVerified to emailVerified.toString(),
    DiagKey.Network to if (online) "online" else "offline",
    DiagKey.Language to language,
    DiagKey.Notifications to notifications.toString(),
    DiagKey.CameraPermission to camera.toString()
)

/** Writes the current [contextKeys]; called whenever one of them may have changed. */
fun refreshContext(context: Context, online: Boolean) {
    val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    contextKeys(
        signedIn = user != null,
        emailVerified = user?.isEmailVerified == true,
        online = online,
        // The language the app really shows, as the analytics name it.
        language = context.getString(R.string.analytics_app_language),
        notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        camera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    ).forEach { (key, value) -> Diagnostics.key(key, value) }
}
