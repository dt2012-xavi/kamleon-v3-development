package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.repositories.NoSignedInUserException
import com.dynatech2012.kamleonuserapp.repositories.asSignedIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignedInActionTest {
    @Test fun withoutAUserNothingIsDoneAndItFails() = runTest {
        var done = false
        val failure = runCatching { asSignedIn<String>(null) { done = true } }.exceptionOrNull()
        assertTrue(failure is NoSignedInUserException)
        assertEquals(false, done)
    }

    @Test fun withAUserItIsDone() = runTest {
        var done: String? = null
        asSignedIn("user") { done = it }
        assertEquals("user", done)
    }
}
