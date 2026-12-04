package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.repositories.SessionData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionDataTest {
    private val session = SessionData()
    private val written = mutableListOf<String>()

    @Test fun aWriteOfTheCurrentSessionHappens() = runTest {
        assertTrue(session.write(session.epoch()) { written += "sample" })
        assertEquals(listOf("sample"), written)
    }

    @Test fun aWriteFromBeforeTheLogoutIsDropped() = runTest {
        val before = session.epoch()
        session.clear { written.clear() }
        assertFalse(session.write(before) { written += "sample" })
        assertTrue(written.isEmpty())
    }

    @Test fun aWriteCannotSlipInWhileClearing() = runTest {
        val before = session.epoch()
        val deleting = CompletableDeferred<Unit>()
        launch { session.clear { deleting.await(); written.clear() } }
        runCurrent()
        val late = async { session.write(before) { written += "sample" } }
        runCurrent()
        assertFalse(late.isCompleted)
        deleting.complete(Unit)
        assertFalse(late.await())
        assertTrue(written.isEmpty())
    }

    /** A push or a return to the tabs can start a load while the logout is still deleting. */
    @Test fun aLoadThatStartsDuringTheLogoutCannotSave() = runTest {
        val deleting = CompletableDeferred<Unit>()
        launch { session.clear { deleting.await(); written.clear() } }
        runCurrent()
        val during = session.epoch()
        val late = async { session.write(during) { written += "sample" } }
        runCurrent()
        deleting.complete(Unit)
        assertFalse(late.await())
        assertTrue(written.isEmpty())
    }

    @Test fun theLogoutWaitsForAWriteInProgressAndThenDeletesIt() = runTest {
        val saving = CompletableDeferred<Unit>()
        launch { session.write(session.epoch()) { saving.await(); written += "sample" } }
        runCurrent()
        val logout = launch { session.clear { written.clear() } }
        runCurrent()
        assertFalse(logout.isCompleted)
        saving.complete(Unit)
        logout.join()
        assertTrue(written.isEmpty())
    }
}
