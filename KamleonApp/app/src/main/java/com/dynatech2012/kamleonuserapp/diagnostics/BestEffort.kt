package com.dynatech2012.kamleonuserapp.diagnostics

import kotlinx.coroutines.CancellationException

/**
 * Runs a step the caller can do without: its failure is reported and goes no further. A cancellation
 * does go further, unlike with runCatching: whoever cancelled wants the work to stop.
 */
internal suspend fun bestEffort(operation: Operation, block: suspend () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Diagnostics.failure(operation, e)
    }
}
