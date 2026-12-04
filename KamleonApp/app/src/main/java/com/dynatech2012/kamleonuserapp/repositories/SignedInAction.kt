package com.dynatech2012.kamleonuserapp.repositories

/** The session was gone when the action needed its user. */
class NoSignedInUserException : Exception("No signed-in user")

/** Runs [action] with the signed-in [user]; without one it fails instead of quietly doing nothing. */
internal suspend fun <U : Any> asSignedIn(user: U?, action: suspend (U) -> Unit) {
    action(user ?: throw NoSignedInUserException())
}
