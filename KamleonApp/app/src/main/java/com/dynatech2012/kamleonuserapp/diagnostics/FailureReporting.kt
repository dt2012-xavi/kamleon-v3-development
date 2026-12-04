package com.dynatech2012.kamleonuserapp.diagnostics

import com.dynatech2012.kamleonuserapp.viewmodels.errorCodeOf
import java.util.concurrent.ExecutionException
import androidx.camera.core.CameraControl
import com.dynatech2012.kamleonuserapp.repositories.MissingAverageException
import com.dynatech2012.kamleonuserapp.models.InvitationException
import com.dynatech2012.kamleonuserapp.network.NetworkUnavailableException
import com.dynatech2012.kamleonuserapp.network.isConnectionProblem
import com.dynatech2012.kamleonuserapp.repositories.Response
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.CancellationException

/** What a failure deserves: an event in Crashlytics, only a line in the trail, or nothing. */
enum class Reporting { RECORD, TRAIL_ONLY, IGNORE }

/**
 * Crashlytics keeps few handled failures, so the ones that say nothing about the app only leave a
 * trail: no network, what the person typed wrong, and answers that are simply out of date.
 */
internal fun reportingOf(operation: Operation, error: Throwable, online: Boolean): Reporting = when {
    error is CancellationException -> Reporting.IGNORE
    // CameraX fails a torch request that another one, or the camera closing, replaced.
    error is CameraControl.OperationCanceledException ||
        (error is ExecutionException && error.cause is CameraControl.OperationCanceledException) -> Reporting.IGNORE
    // Not a failure; the averages note how many were missing, once for the batch.
    error is MissingAverageException -> Reporting.IGNORE
    error is NetworkUnavailableException -> Reporting.TRAIL_ONLY
    !online && error is Exception && error.isConnectionProblem() -> Reporting.TRAIL_ONLY
    error is FirebaseAuthInvalidCredentialsException ||
        error is FirebaseAuthUserCollisionException ||
        error is FirebaseAuthWeakPasswordException ||
        error is FirebaseTooManyRequestsException -> Reporting.TRAIL_ONLY
    error is FirebaseAuthInvalidUserException && operation == Operation.AuthSignIn -> Reporting.TRAIL_ONLY
    error is InvitationException && error.noLongerValid -> Reporting.TRAIL_ONLY
    else -> Reporting.RECORD
}

/** The code the person is shown when the failure is one of the account or its session. */
internal fun errorCodeFor(operation: Operation, error: Throwable): String? =
    if (error is Exception && (operation == Operation.ProfileRead || operation == Operation.SessionEnded)) {
        errorCodeOf(error).label
    } else {
        null
    }

/** The service's own name for the failure; never its message. */
internal fun failureCodeOf(error: Throwable): String = when (error) {
    is FirebaseFirestoreException -> error.code.name
    is FirebaseFunctionsException -> error.code.name
    is FirebaseAuthException -> error.errorCode
    is StorageException -> error.errorCode.toString()
    is InvitationException -> error.reason.name
    else -> "none"
}

/** A failure as it is sent: the operation, the class and the code, with the stack but no message. */
internal class HandledFailure(message: String, cause: Throwable?) : Exception(message, cause)

private const val MAX_CAUSES = 3

/**
 * Copies [error] without anything it says: messages can carry addresses, paths or ids. The first
 * frame names the operation and the code, so Crashlytics groups by them rather than by the library
 * frame that happened to throw.
 */
internal fun sanitized(operation: Operation, error: Throwable): HandledFailure {
    val frame = operationFrame(operation, failureCodeOf(error))
    return copyOf(operation, error, MAX_CAUSES).also { it.stackTrace = arrayOf(frame) + error.stackTrace }
}

/**
 * The frame a handled failure is grouped by. Crashlytics blames the first frame of the app's own
 * package and skips any other, so the name has to live under it.
 */
internal fun operationFrame(operation: Operation, code: String) = StackTraceElement(
    "com.dynatech2012.kamleonuserapp.op.${operation.id.replace('.', '_')}", code, "Operation.kt", 1
)

private fun copyOf(operation: Operation, error: Throwable, causesLeft: Int): HandledFailure {
    val cause = error.cause?.takeIf { causesLeft > 0 && it !== error }?.let { inner ->
        copyOf(operation, inner, causesLeft - 1).also { it.stackTrace = inner.stackTrace }
    }
    return HandledFailure(describe(operation, error), cause)
}

internal fun describe(operation: Operation, error: Throwable): String =
    "${operation.id} ${error.javaClass.simpleName.ifEmpty { "Exception" }} ${failureCodeOf(error)}"

/**
 * Parses each of [items] on its own, so one that cannot be read does not take the rest with it, and
 * reports how many were left out and why.
 */
internal fun <A, B : Any> parseReporting(operation: Operation, items: List<A>, parse: (A) -> B): List<B> {
    val failures = mutableListOf<Throwable>()
    val parsed = items.mapNotNull { item -> runCatching { parse(item) }.onFailure { failures += it }.getOrNull() }
    failures.firstOrNull()?.let { first ->
        Diagnostics.problem(operation, Problem.DOCUMENT_SKIPPED, mapOf(Detail.FAILED to failures.size, Detail.TOTAL to items.size))
        Diagnostics.failure(operation, first)
    }
    return parsed
}

/** A call that could not even be made because there is no signed-in user: reported, and a failure. */
internal fun notSignedIn(operation: Operation, message: String = "User not logged in"): Response.Failure {
    Diagnostics.problem(operation, Problem.NOT_SIGNED_IN)
    return Response.Failure(Exception(message))
}
