package com.example.myapplication.feature.account.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.theme.StudyTextStyles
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
import com.example.myapplication.ui.components.StudyLogo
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

    val colors = MaterialTheme.colorScheme

    Box(modifier.fillMaxSize().background(colors.primaryContainer)) {
    // The lower half keeps the panel colour, so a short form never shows the top colour below it.
    Box(Modifier.fillMaxWidth().fillMaxHeight(0.5f).align(Alignment.BottomCenter).background(colors.background))
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StudyLogo(modifier = Modifier.size(44.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = StudyTextStyles.cardTitle.copy(fontSize = 20.sp),
                    color = colors.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(28.dp))
            Text(
                text = stringResource(R.string.account_auth_title),
                modifier = Modifier.semantics { heading() },
                style = StudyTextStyles.greeting,
                color = colors.onPrimaryContainer
            )
            Spacer(Modifier.height(MaterialTheme.spacing.small))
            Text(
                text = stringResource(mode.subtitle),
                style = StudyTextStyles.body,
                color = colors.onPrimaryContainer
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background, PanelShape)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {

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
            StudyTextField(
                value = email,
                onValueChange = {
                    email = it
                    errorMessage = null
                    statusMessage = null
                },
                modifier = Modifier.fillMaxWidth(),
                fieldModifier = Modifier.keepVisibleWhileTyping(),
                label = stringResource(R.string.account_email),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                enabled = !isSubmitting
            )
        }

        if (mode == AccountFlow.SIGN_IN || mode == AccountFlow.REGISTER || mode == AccountFlow.RESET) {

            if (mode.asksEmail) Spacer(Modifier.height(MaterialTheme.spacing.medium))

            StudyTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = null
                },
                modifier = Modifier.fillMaxWidth(),
                fieldModifier = Modifier.keepVisibleWhileTyping(),
                label = stringResource(
                    if (mode == AccountFlow.RESET) R.string.account_new_password else R.string.account_password
                ),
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

            StudyTextField(
                value = verificationCode,
                onValueChange = { value ->
                    verificationCode = value.filter(Char::isDigit).take(6)
                    errorMessage = null
                },
                modifier = Modifier.fillMaxWidth(),
                fieldModifier = Modifier.keepVisibleWhileTyping(),
                label = stringResource(R.string.account_email_code),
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
                style = StudyTextStyles.secondary,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (isSubmitting && serverIsSlow) {
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            Text(
                text = stringResource(R.string.server_waking_up),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = StudyTextStyles.secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(MaterialTheme.spacing.extraLarge))
        PrimaryButton(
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
            modifier = Modifier.fillMaxWidth(),
            enabled = !isSubmitting && mode.canSubmit(email, password, verificationCode)
        ) {

            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(stringResource(mode.action), style = StudyTextStyles.buttonPrimary)
            }

        }
        Spacer(Modifier.height(MaterialTheme.spacing.small))

        when (mode) {
            AccountFlow.SIGN_IN -> {
                AccountLink(stringResource(R.string.account_need_account), onClick = { mode = AccountFlow.REGISTER }, enabled = !isSubmitting)
                AccountLink(stringResource(R.string.account_forgot_password), onClick = { mode = AccountFlow.FORGOT }, enabled = !isSubmitting)
                AccountLink(stringResource(R.string.account_resend_verification), onClick = { mode = AccountFlow.RESEND }, enabled = !isSubmitting)
            }

            AccountFlow.REGISTER -> AccountLink(stringResource(R.string.account_already_have_account), onClick = { mode = AccountFlow.SIGN_IN }, enabled = !isSubmitting)

            AccountFlow.VERIFY -> {
                AccountLink(stringResource(R.string.account_resend_verification), onClick = { mode = AccountFlow.RESEND }, enabled = !isSubmitting)
                AccountLink(stringResource(R.string.account_back_to_sign_in), onClick = { mode = AccountFlow.SIGN_IN }, enabled = !isSubmitting)
            }

            AccountFlow.RESET -> AccountLink(stringResource(R.string.account_send_another_reset_code), onClick = { mode = AccountFlow.FORGOT }, enabled = !isSubmitting)

            AccountFlow.RESEND, AccountFlow.FORGOT -> AccountLink(stringResource(R.string.account_back_to_sign_in), onClick = { mode = AccountFlow.SIGN_IN }, enabled = !isSubmitting)
        }

        if (onCancel != null) {
            Spacer(Modifier.height(MaterialTheme.spacing.small))
            SecondaryButton(
                text = stringResource(R.string.account_continue_without_account),
                onClick = onCancel,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )
        }

        }
    }
    }
}

/** The form panel rises from below with rounded top corners. */
private val PanelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

@Composable
private fun AccountLink(text: String, onClick: () -> Unit, enabled: Boolean) {
    QuietButton(text = text, onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun AccountNotice(message: String) {
    Text(
        text = message,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = StudyTextStyles.secondary,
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
