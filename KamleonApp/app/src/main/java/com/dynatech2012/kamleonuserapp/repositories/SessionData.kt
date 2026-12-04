package com.dynatech2012.kamleonuserapp.repositories

import com.dynatech2012.kamleonuserapp.diagnostics.Diagnostics
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps what one session loads from reaching the next: a load that was still running when the user
 * logged out must not save that user's samples on a phone that has just been cleared.
 *
 * A load takes the [epoch] when it starts and saves through [write]; the logout deletes through [clear].
 */
@Singleton
class SessionData @Inject constructor() {
    private val mutex = Mutex()

    @Volatile
    private var current = 0

    fun epoch(): Int = current

    /** Ends the current session and deletes what it left; nothing of it can be saved afterwards. */
    suspend fun clear(block: suspend () -> Unit) = mutex.withLock {
        current++
        block()
    }

    /** Runs [block] only if the session that took [epoch] is still the current one; says whether it did. */
    suspend fun write(epoch: Int, block: suspend () -> Unit): Boolean = mutex.withLock {
        if (epoch != current) {
            Diagnostics.trail("session.logout dropped a write of the finished session")
            false
        } else {
            block()
            true
        }
    }
}
