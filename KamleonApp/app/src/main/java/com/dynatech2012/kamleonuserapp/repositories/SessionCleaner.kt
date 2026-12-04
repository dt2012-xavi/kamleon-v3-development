package com.dynatech2012.kamleonuserapp.repositories

import com.dynatech2012.kamleonuserapp.diagnostics.Problem
import com.dynatech2012.kamleonuserapp.diagnostics.Operation
import com.dynatech2012.kamleonuserapp.diagnostics.Diagnostics
import android.content.Context
import com.dynatech2012.kamleonuserapp.utils.SharedPrefUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What belongs to the signed-in user on this device, apart from the sign-in itself: the messaging
 * token in their profile, the local measurements and the saved preferences. Used by the logout in
 * Settings and when the session cannot be used (the server refuses the profile), so that whoever
 * signs in next on this phone does not inherit it.
 */
class SessionCleaner @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val firestoreRepo: FirestoreDataSource,
    private val databaseRepository: DatabaseDataSource,
    private val sessionData: SessionData
) {
    /** [signOut] runs once the data is gone and before anything can be saved again. */
    suspend fun clearLocalData(signOut: suspend () -> Unit) {
        // Firestore only confirms a write once the server has it: with no network, or with a refused
        // session, it never would, and the logout would hang. It is best effort.
        val removed = withTimeoutOrNull(REMOTE_STEP_TIMEOUT_MS) { firestoreRepo.deleteToken() }
        // Cut short, so the gate never heard of it: this phone may keep getting the user's pushes.
        if (removed == null) Diagnostics.problem(Operation.PushRemove, Problem.NOT_CONFIRMED)
        // A load still running cannot save anything of this user once this starts.
        sessionData.clear {
            databaseRepository.deleteAllMeasures()
            SharedPrefUtil(appContext).removeUser()
            signOut()
        }
    }

    private companion object {
        const val REMOTE_STEP_TIMEOUT_MS = 3_000L
    }
}
