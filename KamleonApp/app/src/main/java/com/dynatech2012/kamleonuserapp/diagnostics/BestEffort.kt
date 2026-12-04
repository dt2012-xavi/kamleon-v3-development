package com.dynatech2012.kamleonuserapp.diagnostics

import com.dynatech2012.kamleonuserapp.repositories.Response
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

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

/**
 * [steps] that tidy up after something already done. They have their own time limit and cannot change
 * the answer: outside the call that did it, so that running late there does not turn it into a failure.
 */
internal suspend fun <T : Any> afterwards(
    done: Response<T>,
    timeoutMs: Long,
    operation: Operation,
    steps: suspend (T) -> Unit
): Response<Unit> = when (done) {
    is Response.Success -> {
        if (withTimeoutOrNull(timeoutMs) { steps(done.data) } == null) {
            Diagnostics.problem(operation, Problem.NOT_CONFIRMED)
        }
        Response.Success(Unit)
    }
    is Response.Failure -> done
    is Response.Loading -> done
    is Response.Inactive -> done
}
