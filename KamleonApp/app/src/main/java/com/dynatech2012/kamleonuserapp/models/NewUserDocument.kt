package com.dynatech2012.kamleonuserapp.models

/*
 * The `users/{uid}` document of a new free user, as the web expects it (contract of 2026-12-03, from
 * the web's `createUser`). It is written as a map: it holds fields the app never reads, which
 * [CustomUser] leaves out so that profiles of any age and origin keep parsing.
 */

private const val NAME_MAX_LENGTH = 64
private val NOT_IN_A_NAME = Regex("[^\\p{L}\\p{M}\\p{N}\\p{Z}\\s'-]")

/** A name or surname as the web accepts it; empty when nothing of it is left. */
fun cleanName(raw: String): String = raw
    // Phone keyboards type a curly apostrophe, which the web's characters do not include.
    .replace('’', '\'')
    .replace(NOT_IN_A_NAME, "")
    .trim()
    .take(NAME_MAX_LENGTH)
    .trim()

/**
 * [profile]'s own data plus what every new user starts with. [createdAt] is the server's time;
 * [languageId] is `en`, `es` or `cat`.
 */
fun newUserDocument(profile: CustomUser, createdAt: Any, languageId: String): Map<String, Any?> = mapOf(
    "userID" to profile.userID,
    "email" to profile.email,
    "name" to profile.name,
    "lastName" to profile.lastName,
    "dateOfBirth" to profile.dateOfBirth,
    "createdAt" to createdAt,
    "userStatus" to UserStatus.active.name,
    "legal" to mapOf(
        "healthConsent" to profile.legal.healthConsent,
        "privacyPolicyApp" to profile.legal.privacyPolicyApp,
        "privacyPolicyWeb" to false,
        "privacyPolicyAdmin" to false
    ),
    "kamleonPermissions" to mapOf(
        "organizationID" to "",
        "centerID" to "",
        "teamID" to "",
        "userType" to "",
        "userRole" to "",
        "permissions" to emptyList<String>(),
        "status" to "",
        "roster" to false
    ),
    "organizationsPermissions" to emptyMap<String, Any>(),
    "centersPermissions" to emptyMap<String, Any>(),
    "teamsPermissions" to emptyMap<String, Any>(),
    "userTypes" to listOf(""),
    "address" to "",
    "country" to "",
    "city" to "",
    "phone" to "",
    "imageUrl" to "",
    "rfid" to "",
    "pin" to profile.pin,
    "gender" to Gender.none.name,
    "height" to null,
    "weight" to null,
    "token" to null,
    "notifications" to emptyMap<String, Boolean>(),
    "settings" to mapOf("firstLogin" to true),
    "onboarding" to mapOf("orgAdmin" to false, "centerAdmin" to false, "teamAdmin" to false),
    "languageID" to languageId
)
