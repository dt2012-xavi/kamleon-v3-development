package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.diagnostics.Operation
import com.dynatech2012.kamleonuserapp.diagnostics.Reporting
import com.dynatech2012.kamleonuserapp.diagnostics.failureCodeOf
import com.dynatech2012.kamleonuserapp.diagnostics.reportingOf
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Test

/** The cases that need Firebase's own exceptions, which only exist on a device. */
class FailureReportingDeviceTest {
    private fun reporting(e: Throwable, operation: Operation = Operation.ProfileRead) = reportingOf(operation, e, true)

    @Test fun whatThePersonTypedWrongOnlyLeavesATrail() {
        listOf(
            FirebaseAuthInvalidCredentialsException("ERROR_WRONG_PASSWORD", "m"),
            FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "m"),
            FirebaseTooManyRequestsException("m"),
        ).forEach { assertEquals(it.javaClass.simpleName, Reporting.TRAIL_ONLY, reporting(it)) }
    }

    @Test fun anUnknownUserOnlyMattersOutsideTheSignIn() {
        val e = FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", "m")
        assertEquals(Reporting.TRAIL_ONLY, reporting(e, operation = Operation.AuthSignIn))
        assertEquals(Reporting.RECORD, reporting(e))
    }

    @Test fun theCodeIsTheServicesOwn() {
        assertEquals(
            "PERMISSION_DENIED",
            failureCodeOf(FirebaseFirestoreException("m", FirebaseFirestoreException.Code.PERMISSION_DENIED))
        )
        assertEquals("ERROR_USER_DISABLED", failureCodeOf(FirebaseAuthInvalidUserException("ERROR_USER_DISABLED", "m")))
    }
}
