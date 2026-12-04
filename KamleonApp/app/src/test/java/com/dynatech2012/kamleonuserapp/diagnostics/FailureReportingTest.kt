package com.dynatech2012.kamleonuserapp.diagnostics

import com.dynatech2012.kamleonuserapp.models.InvitationException
import com.dynatech2012.kamleonuserapp.network.NetworkTimeoutException
import com.dynatech2012.kamleonuserapp.network.NetworkUnavailableException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class FailureReportingTest {
    private fun reporting(e: Throwable, online: Boolean = true, operation: Operation = Operation.ProfileRead) =
        reportingOf(operation, e, online)

    @Test fun aCallSkippedWithoutNetworkOnlyLeavesATrail() =
        assertEquals(Reporting.TRAIL_ONLY, reporting(NetworkUnavailableException()))

    @Test fun aConnectionProblemIsRecordedOnlyWhenThereWasNetwork() {
        assertEquals(Reporting.TRAIL_ONLY, reporting(NetworkTimeoutException(1), online = false))
        assertEquals(Reporting.RECORD, reporting(NetworkTimeoutException(1), online = true))
        assertEquals(Reporting.TRAIL_ONLY, reporting(IOException(), online = false))
    }

    @Test fun anInvitationAlreadyAnsweredOnlyLeavesATrail() {
        assertEquals(Reporting.TRAIL_ONLY, reporting(InvitationException(InvitationException.Reason.EXPIRED)))
        assertEquals(Reporting.RECORD, reporting(InvitationException(InvitationException.Reason.UNKNOWN_ROLE)))
    }

    @Test fun anythingElseIsRecorded() = assertEquals(Reporting.RECORD, reporting(IllegalStateException()))

    @Test fun theCodeSaysWhichFailureItWas() {
        assertEquals("EMAIL_MISMATCH", failureCodeOf(InvitationException(InvitationException.Reason.EMAIL_MISMATCH)))
        assertEquals("none", failureCodeOf(IllegalStateException()))
    }
}
