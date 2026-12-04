package com.dynatech2012.kamleonuserapp.diagnostics

import android.annotation.SuppressLint
import androidx.camera.core.CameraControl
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CancellationTest {
    private val fake = FakeBackend()

    @Before fun start() {
        Diagnostics.resetForTest()
        Diagnostics.init(fake) { true }
    }

    @After fun stop() = Diagnostics.resetForTest()

    /** A second tap on the torch, or leaving the scanner, cancels the request in flight. */
    // Only CameraX makes these in the app; the test needs one.
    @SuppressLint("RestrictedApi")
    @Test fun aReplacedTorchRequestIsNotAFailure() {
        val replaced = CameraControl.OperationCanceledException("replaced")
        Diagnostics.failure(Operation.CameraTorch, replaced)
        Diagnostics.failure(Operation.CameraTorch, ExecutionException(replaced))
        assertTrue(fake.records.isEmpty())
    }

    @Test fun aTorchThatFailsStillIs() {
        Diagnostics.failure(Operation.CameraTorch, ExecutionException(IllegalStateException()))
        assertEquals(1, fake.records.size)
    }

    @Test fun aCancellationGoesThrough() = runTest {
        val thrown = runCatching { bestEffort(Operation.InvitationsName) { throw CancellationException("closed") } }
        assertTrue(thrown.exceptionOrNull() is CancellationException)
        assertTrue(fake.records.isEmpty())
    }

    @Test fun aFailedStepIsReportedAndSwallowed() = runTest {
        bestEffort(Operation.InvitationsName) { error("down") }
        assertEquals("invitations.name IllegalStateException none", fake.records.single().message)
    }
}
