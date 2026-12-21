package com.example.myapplication.feature.account.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import com.example.myapplication.ui.theme.spacing
import kotlinx.coroutines.delay
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.ui.components.keepVisibleWhileTyping
import com.example.myapplication.feature.account.data.AccountDataLink
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.core.data.remote.StudyApiException
import com.example.myapplication.feature.account.domain.model.AccountSession
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

@Composable
fun AccountScreen(
    installationId: String,
    onCancel: (() -> Unit)? = null,
    trialExpired: Boolean = false,
    loginRequired: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val studyApiClient = remember { StudyApiClient() }
    val accountDataLink = remember(context) { AccountDataLink(context, AccountSessionStore(context)) }
    val unexpectedResponseMessage = stringResource(R.string.account_unexpected_response)
    val rateLimitMessage = stringResource(R.string.account_rate_limited)
    val linkFailedMessage = stringResource(R.string.account_link_failed)
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var verificationCode by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(AccountFlow.SIGN_IN) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    var serverIsSlow by remember { mutableStateOf(false) }
    val connectionMessage = stringResource(R.string.server_connection_failed)
    val verificationSentMessage = stringResource(R.string.account_verification_sent)
    val resetSentMessage = stringResource(R.string.account_reset_sent)
    val passwordUpdatedMessage = stringResource(R.string.account_password_updated)

    // A sleeping server takes up to a minute to answer: say so instead of leaving a silent spinner.
    LaunchedEffect(isSubmitting) {
        serverIsSlow = false

        if (isSubmitting) {
            delay(SLOW_SERVER_HINT_MILLIS)
            serverIsSlow = true
        }

    }

    suspend fun finishAuthentication(session: AccountSession) {
        try {
            accountDataLink.completeAuthentication(installationId, session)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            throw AccountDataLinkException(exception)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.spacing.extraLarge, vertical = MaterialTheme.spacing.huge),
        verticalArrangement = Arrangement.Center
    ) {
        // The app icon already has its own colours and rounded square.
        Image(
            painter = painterResource(R.drawable.ic_study_brand),
            contentDescription = null,
            modifier = Modifier.size(64.dp)
        )
        Spacer(Modifier.height(MaterialTheme.spacing.extraLarge))
        Text(
            text = stringResource(R.string.account_auth_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(MaterialTheme.spacing.small))
        Text(
            text = stringResource(mode.subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (loginRequired) {
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            AccountNotice(stringResource(R.string.account_login_required))
        }

        if (trialExpired) {
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            AccountNotice(stringResource(R.string.trial_expired_preserved))
        }

        Spacer(Modifier.height(MaterialTheme.spacing.extraLarge))

        // The code screens already know the address; showing it again only adds noise.
        if (mode.asksEmail) {
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    errorMessage = null
                    statusMessage = null
                },
                modifier = Modifier.fillMaxWidth().keepVisibleWhileTyping(),
                label = { Text(stringResource(R.string.account_email)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                enabled = !isSubmitting
            )
        }

        if (mode == AccountFlow.SIGN_IN || mode == AccountFlow.REGISTER || mode == AccountFlow.RESET) {

            if (mode.asksEmail) Spacer(Modifier.height(MaterialTheme.spacing.medium))

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = null
                },
                modifier = Modifier.fillMaxWidth().keepVisibleWhileTyping(),
                label = {
                    Text(
                        stringResource(
                            if (mode == AccountFlow.RESET) R.string.account_new_password
                            else R.string.account_password
                        )
                    )
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(
                                if (showPassword) R.string.account_hide_password else R.string.account_show_password
                            )
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                enabled = !isSubmitting
            )
        }

        if (mode == AccountFlow.VERIFY || mode == AccountFlow.RESET) {

            if (mode == AccountFlow.RESET) Spacer(Modifier.height(MaterialTheme.spacing.medium))

            OutlinedTextField(
                value = verificationCode,
                onValueChange = { value ->
                    verificationCode = value.filter(Char::isDigit).take(6)
                    errorMessage = null
                },
                modifier = Modifier.fillMaxWidth().keepVisibleWhileTyping(),
                label = { Text(stringResource(R.string.account_email_code)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                enabled = !isSubmitting
            )
        }

        statusMessage?.let { message ->
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            AccountNotice(message)
        }
        errorMessage?.let { message ->
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            Text(
                text = message,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (isSubmitting && serverIsSlow) {
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            Text(
                text = stringResource(R.string.server_waking_up),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(MaterialTheme.spacing.extraLarge))
        Button(
            onClick = {
                scope.launch {
                    isSubmitting = true
                    errorMessage = null
                    statusMessage = null

                    try {

                        when (mode) {
                            AccountFlow.SIGN_IN -> {
                                val session = withContext(Dispatchers.IO) {
                                    studyApiClient.authenticate(email.trim(), password)
                                }
                                finishAuthentication(session)
                            }

                            AccountFlow.REGISTER -> {
                                withContext(Dispatchers.IO) {
                                    studyApiClient.register(email.trim(), password)
                                }
                                mode = AccountFlow.VERIFY
                                statusMessage = verificationSentMessage
                            }

                            AccountFlow.VERIFY -> {
                                val session = withContext(Dispatchers.IO) {
                                    studyApiClient.verifyEmail(email.trim(), verificationCode)
                                }
                                finishAuthentication(session)
                            }

                            AccountFlow.RESEND -> {
                                withContext(Dispatchers.IO) {
                                    studyApiClient.resendVerification(email.trim())
                                }
                                statusMessage = verificationSentMessage
                                mode = AccountFlow.VERIFY
                            }

                            AccountFlow.FORGOT -> {
                                withContext(Dispatchers.IO) {
                                    studyApiClient.requestPasswordReset(email.trim())
                                }
                                statusMessage = resetSentMessage
                                mode = AccountFlow.RESET
                            }

                            AccountFlow.RESET -> {
                                withContext(Dispatchers.IO) {
                                    studyApiClient.resetPassword(
                                        email.trim(),
                                        verificationCode,
                                        password
                                    )
                                }
                                statusMessage = passwordUpdatedMessage
                                password = ""
                                verificationCode = ""
                                mode = AccountFlow.SIGN_IN
                            }
                        }

                    } catch (exception: IOException) {
                        errorMessage = when {
                            exception is StudyApiException && exception.statusCode == 429 -> rateLimitMessage
                            exception is StudyApiException -> exception.userMessage()
                            else -> connectionMessage
                        }
                    } catch (exception: JSONException) {
                        errorMessage = unexpectedResponseMessage
                    } catch (exception: AccountDataLinkException) {
                        errorMessage = linkFailedMessage
                    } finally {
                        isSubmitting = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = !isSubmitting && mode.canSubmit(email, password, verificationCode)
        ) {

            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(stringResource(mode.action))
            }

        }

        when (mode) {
            AccountFlow.SIGN_IN -> {
                TextButton(
                    onClick = { mode = AccountFlow.REGISTER },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting
                ) {
                    Text(stringResource(R.string.account_need_account))
                }
                TextButton(
                    onClick = { mode = AccountFlow.FORGOT },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting
                ) {
                    Text(stringResource(R.string.account_forgot_password))
                }
                TextButton(
                    onClick = { mode = AccountFlow.RESEND },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting
                ) {
                    Text(stringResource(R.string.account_resend_verification))
                }
            }

            AccountFlow.REGISTER -> TextButton(
                onClick = { mode = AccountFlow.SIGN_IN },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting
            ) {
                Text(stringResource(R.string.account_already_have_account))
            }

            AccountFlow.VERIFY -> {
                TextButton(
                    onClick = { mode = AccountFlow.RESEND },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting
                ) {
                    Text(stringResource(R.string.account_resend_verification))
                }
                TextButton(
                    onClick = { mode = AccountFlow.SIGN_IN },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting
                ) {
                    Text(stringResource(R.string.account_back_to_sign_in))
                }
            }

            AccountFlow.RESET -> TextButton(
                onClick = { mode = AccountFlow.FORGOT },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting
            ) {
                Text(stringResource(R.string.account_send_another_reset_code))
            }

            AccountFlow.RESEND, AccountFlow.FORGOT -> TextButton(
                onClick = { mode = AccountFlow.SIGN_IN },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting
            ) {
                Text(stringResource(R.string.account_back_to_sign_in))
            }
        }

        if (onCancel != null) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting
            ) {
                Text(stringResource(R.string.account_continue_without_account))
            }
        }

    }
}

@Composable
private fun AccountNotice(message: String) {
    Text(
        text = message,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(MaterialTheme.spacing.medium)
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
}

private const val SLOW_SERVER_HINT_MILLIS = 3_000L

private class AccountDataLinkException(cause: Throwable) : RuntimeException(cause)

private enum class AccountFlow(val subtitle: Int, val action: Int) {
    SIGN_IN(R.string.account_auth_subtitle, R.string.account_sign_in),
    REGISTER(R.string.account_register_subtitle, R.string.account_create),
    VERIFY(R.string.account_verify_subtitle, R.string.account_verify_email),
    RESEND(R.string.account_resend_subtitle, R.string.account_send_verification_code),
    FORGOT(R.string.account_forgot_subtitle, R.string.account_send_reset_code),
    RESET(R.string.account_reset_subtitle, R.string.account_reset_password);

    val asksEmail: Boolean
        get() = this != VERIFY && this != RESET

    fun canSubmit(email: String, password: String, code: String): Boolean {

        if (email.isBlank()) return false

        return when (this) {
            SIGN_IN, REGISTER -> password.isNotBlank()
            VERIFY -> code.length == 6
            RESEND, FORGOT -> true
            RESET -> code.length == 6 && password.isNotBlank()
        }

    }
}

private fun IOException.userMessage(): String {

    if (this !is StudyApiException || responseBody.isBlank()) return message.orEmpty()

    return try {
        JSONObject(responseBody).optString("detail").ifBlank { message.orEmpty() }
    } catch (exception: JSONException) {
        message.orEmpty()
    }
}
