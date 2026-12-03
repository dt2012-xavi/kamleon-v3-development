package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.viewmodels.LoginState
import com.dynatech2012.kamleonuserapp.viewmodels.signInWasAccepted
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignInAcceptedTest {
    @Test
    fun acceptedWhateverStandsInTheWayAfterwards() {
        listOf(
            6, 7, LoginState.PROFILE_MISSING, LoginState.EMAIL_NOT_VERIFIED, LoginState.ACCOUNT_REJECTED,
            LoginState.PROFILE_RETRY, LoginState.POLICY_RETRY
        ).forEach { assertTrue("state $it", signInWasAccepted(it)) }
    }

    @Test
    fun aFailedOrUnfinishedSignInIsNot() {
        listOf(
            0, 1, 3, 5, LoginState.UNKNOWN, LoginState.WRONG_PASSWORD, LoginState.USER_NOT_FOUND,
            LoginState.INVALID_EMAIL, LoginState.NETWORK, LoginState.ACCOUNT_EXISTS,
            LoginState.ACCOUNT_DISABLED, LoginState.TOO_MANY_ATTEMPTS
        ).forEach { assertFalse("state $it", signInWasAccepted(it)) }
    }
}
