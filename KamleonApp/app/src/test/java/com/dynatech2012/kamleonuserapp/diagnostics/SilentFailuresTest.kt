package com.dynatech2012.kamleonuserapp.diagnostics

import com.dynatech2012.kamleonuserapp.security.PasswordBreachChecker
import com.dynatech2012.kamleonuserapp.security.PasswordPolicy
import com.dynatech2012.kamleonuserapp.security.PasswordPolicyResult
import com.dynatech2012.kamleonuserapp.security.PasswordStrength
import com.dynatech2012.kamleonuserapp.security.PasswordStrengthEstimator
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SilentFailuresTest {
    private val fake = FakeBackend()

    @Before fun start() {
        Diagnostics.resetForTest()
        Diagnostics.init(fake) { true }
    }

    @After fun stop() = Diagnostics.resetForTest()

    @Test fun skippedDocumentsAreCounted() {
        val parsed = parseReporting(Operation.InvitationsParse, listOf("1", "x", "3")) { it.toInt() }
        assertEquals(listOf(1, 3), parsed)
        val skipped = fake.records.indexOfFirst { it.message == "invitations.parse DOCUMENT_SKIPPED" }
        assertEquals(mapOf("operation" to "invitations.parse", "failed" to "1", "total" to "3"), fake.recordKeys[skipped])
        assertTrue(fake.records.any { it.message == "invitations.parse NumberFormatException none" })
    }

    @Test fun nothingSkippedReportsNothing() {
        parseReporting(Operation.InvitationsParse, listOf("1")) { it.toInt() }
        assertTrue(fake.records.isEmpty())
    }

    @Test fun anUnavailableBreachCheckIsReportedAndStillAccepts() = runTest {
        val seen = mutableListOf<Throwable>()
        val down = IOException("down")
        val policy = PasswordPolicy(
            PasswordStrengthEstimator { PasswordStrength.STRONG },
            PasswordBreachChecker { throw down },
            onBreachCheckFailed = { seen += it }
        )
        assertEquals(PasswordPolicyResult.Valid, policy.validate("a-long-enough-password-1!"))
        assertEquals(1, seen.size)
    }
}
