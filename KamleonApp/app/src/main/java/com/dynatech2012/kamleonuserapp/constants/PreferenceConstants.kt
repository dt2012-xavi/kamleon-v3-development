package com.dynatech2012.kamleonuserapp.constants

/**
 *
 * <font color="teal">
 * Edu:<br></br>
 * Constant class. It is final to prevent be extended <br></br>
 * It has a private constructor to prevent being instantiated
</font> */
object PreferenceConstants {
    const val PREF_USER_EMAIL = "email"
    const val PREF_USER_PASSWORD = "password"
    const val PREF_DATEFIRESTORE = "lastDateFirestoreChecked"
    const val PREF_REALTIMEDAILY = "lastDateRealtimeDailyChecked"
    const val PREF_REALTIMEMONTHLY = "lastDateRealtimeMonthlyChecked"
    const val PREF_USER_ASKED_FOR_PERMISSION = "permissions"
    const val PREF_FIRST_LOGIN = "firstLogin"
    const val PREF_ACCEPTED_POLICY = "acceptedPolicy"
    /** The date of the oldest sample that could not be read, to ask for it again. */
    const val PREF_MEASURES_RETRY_FROM = "measuresRetryFrom"
    /** The days and months whose average is still to be fetched. */
    const val PREF_PENDING_AVERAGE_DAYS = "pendingAverageDays"
    const val PREF_PENDING_AVERAGE_MONTHS = "pendingAverageMonths"
    /** The days and months the server has no average for. */
    const val PREF_ABSENT_AVERAGE_DAYS = "absentAverageDays"
    const val PREF_ABSENT_AVERAGE_MONTHS = "absentAverageMonths"
    const val PREF_SEEN_AVERAGE_DAYS = "seenAverageDays"
    const val PREF_SEEN_AVERAGE_MONTHS = "seenAverageMonths"
    /** The installation ID this phone last saved in the user's pushDevices, to replace it when it changes. */
    const val PREF_PUSH_FID = "pushFid"
    /** Whether the scanner's how-to sheet has been shown once; after that it opens from its button. */
    const val PREF_SCAN_INTRO_SEEN = "scanIntroSeen"
    /** Whether the app already asked for the camera, to tell a refusal for good from a first time. */
    const val PREF_CAMERA_ASKED = "cameraPermissionAsked"
}