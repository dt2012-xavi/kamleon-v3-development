package com.dynatech2012.kamleonuserapp.utils

/**
 * Runs [load] one at a time. Requests made while it is running don't start another one beside it:
 * together they ask for a single further run once it ends, so nothing that arrived late is missed.
 */
class CoalescedLoad(private val load: suspend () -> Unit) {
    private var running = false
    private var askedAgain = false

    suspend fun request() {
        synchronized(this) {
            if (running) {
                askedAgain = true
                return
            }
            running = true
        }
        try {
            do load() while (takeAskedAgain())
        } catch (e: Throwable) {
            synchronized(this) {
                running = false
                askedAgain = false
            }
            throw e
        }
    }

    /** Whether another run was asked for; when none was, the load is over. */
    private fun takeAskedAgain(): Boolean = synchronized(this) {
        askedAgain.also {
            askedAgain = false
            if (!it) running = false
        }
    }
}
