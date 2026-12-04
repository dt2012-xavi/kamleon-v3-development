package com.dynatech2012.kamleonuserapp.diagnostics

/*
 * One name for each screen in the crash reports, in the web's taxonomy (section/view) that analytics
 * uses, extended to the screens analytics does not count. iOS uses the same.
 */

internal fun screenNameOf(section: String, view: String?): String = listOfNotNull(section, view).joinToString("/")

private val DESTINATIONS = mapOf(
    "splashFragment" to "startup/splash",
    "loginFragment" to "access/login",
    "registerFragment" to "access/register",
    "onboardingFragment" to "access/onboarding",
    "privacyFragment" to "access/privacy",
    "forgotPwdFragment" to "access/forgot-password",
    "homeFragment" to "home",
    "analyticFragment" to "my-data/overview",
    "graphicsFragment" to "my-data/metric-detail",
    "settingFragment" to "account/profile",
    "tutorialFragment" to "tutorial",
    // The container of the tabs: what is on it says which screen it is.
    "tabFragment" to null
)

/** The name of a navigation destination, or null when it is not a screen of its own. */
internal fun screenNameOfDestination(destination: String): String? =
    if (destination in DESTINATIONS) DESTINATIONS[destination] else destination
