package com.example.myapplication

import com.example.myapplication.feature.account.ui.AccountFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountErrorMessageTest {
    @Test
    fun anInvalidRequestIsExplainedByTheStepThatSentIt() {
        assertEquals(R.string.account_invalid_email_or_password, AccountFlow.SIGN_IN.errorMessage(400))
        assertEquals(R.string.account_invalid_email_or_password, AccountFlow.REGISTER.errorMessage(400))
        assertEquals(R.string.account_invalid_code, AccountFlow.VERIFY.errorMessage(400))
        assertEquals(R.string.account_invalid_email, AccountFlow.RESEND.errorMessage(400))
        assertEquals(R.string.account_invalid_email, AccountFlow.FORGOT.errorMessage(400))
        assertEquals(R.string.account_invalid_code_or_password, AccountFlow.RESET.errorMessage(400))
    }

    @Test
    fun everyOtherRefusalUsesTheAppsOwnText() {
        assertEquals(R.string.account_invalid_credentials, AccountFlow.SIGN_IN.errorMessage(401))
        assertEquals(R.string.account_email_not_verified, AccountFlow.SIGN_IN.errorMessage(403))
        assertEquals(R.string.account_rate_limited, AccountFlow.SIGN_IN.errorMessage(429))
        assertEquals(R.string.account_unexpected_response, AccountFlow.SIGN_IN.errorMessage(503))
    }
}
