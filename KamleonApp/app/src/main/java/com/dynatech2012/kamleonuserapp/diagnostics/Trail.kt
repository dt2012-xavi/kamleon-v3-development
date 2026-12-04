package com.dynatech2012.kamleonuserapp.diagnostics

import android.app.Activity
import android.app.Application
import android.content.res.Resources
import android.os.Bundle
import androidx.navigation.NavController

/*
 * The trail of what happened before a failure: Crashlytics only draws one by itself with Google
 * Analytics, which the app does not have.
 */

/** The analytics properties that may travel in a crash report: closed lists, never an identifier. */
private val TRAIL_PROPS = setOf(
    "flow", "step", "outcome", "exitType", "entry", "errorCode", "section", "view", "metric",
    "drawer", "context", "skipped", "pendingSession"
)

internal fun trailPropsOf(props: Map<String, Any>): Map<String, Any> = props.filterKeys { it in TRAIL_PROPS }

/** Notes every screen this navigation host shows, by the name of its destination. */
fun NavController.leaveTrail(resources: Resources) {
    addOnDestinationChangedListener { _, destination, _ ->
        val entry = runCatching { resources.getResourceEntryName(destination.id) }.getOrDefault("unknown")
        val name = screenNameOfDestination(entry) ?: return@addOnDestinationChangedListener
        Diagnostics.trail("screen $name")
        Diagnostics.key(DiagKey.Screen, name)
    }
}

/** Tells [onChange] when the app comes to the front and when it leaves it. */
class ForegroundTracker(private val onChange: (inFront: Boolean) -> Unit) : Application.ActivityLifecycleCallbacks {
    private var started = 0
    private var rebuilding = false

    override fun onActivityStarted(activity: Activity) {
        // An activity being rebuilt (a rotation, a language change) never left the front.
        if (started++ == 0 && !rebuilding) onChange(true)
        rebuilding = false
    }

    override fun onActivityStopped(activity: Activity) {
        rebuilding = activity.isChangingConfigurations
        if (--started == 0 && !rebuilding) onChange(false)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
