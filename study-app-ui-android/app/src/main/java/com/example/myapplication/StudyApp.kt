package com.example.myapplication

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.core.data.remote.StudyHttpClient
import com.example.myapplication.feature.account.data.AccountDataLink
import com.example.myapplication.feature.account.data.AccountDeletion
import com.example.myapplication.feature.account.data.local.AccountAccess
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.account.data.local.TrialPeriodStore
import com.example.myapplication.feature.account.ui.AccountDeletionDialog
import com.example.myapplication.feature.account.ui.AccountScreen
import com.example.myapplication.feature.pomodoro.data.service.PomodoroNotificationService
import com.example.myapplication.ui.theme.StudyTheme
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000

@Composable
fun StudyApp(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    isInPictureInPictureMode: Boolean = false,
    onPomodoroRunningChange: (Boolean) -> Unit = {},
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {}
) {
    val context = LocalContext.current
    val accountSessionStore = remember(context) { AccountSessionStore(context) }
    val accountDataLink = remember(context, accountSessionStore) { AccountDataLink(context, accountSessionStore) }
    val accountDeletion = remember(context) { AccountDeletion(context) }
    var accessAttempt by remember(context) { mutableIntStateOf(0) }
    var access by remember(context, accessAttempt) { mutableStateOf<Result<AppAccess>?>(null) }

    LaunchedEffect(context, accessAttempt) {
        try {
            val (installationId, deadline) = withContext(Dispatchers.IO) {
                val id = DeviceIdentityStore(context).installationId()
                val trial = TrialPeriodStore(context)
                val deadline = trial.deadlineMillis()
                trial.scheduleExpiry(context, id)
                accountSessionStore.schedulePendingRevocations()
                id to deadline
            }
            accountSessionStore.observeAccess().collect { account ->
                access = Result.success(AppAccess(installationId, deadline, account))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            access = Result.failure(failure)
        }
    }

    val current = access?.getOrNull()

    if (current == null) {
        LocalDataStatus(
            loadingMessage = R.string.account_loading,
            errorMessage = R.string.account_load_error.takeIf { access?.isFailure == true },
            onRetry = { accessAttempt++ }
        )
        return
    }

    val installationId = current.installationId
    val accountSession = current.account.session
    val loginRequired = current.account.loginRequired
    val accountId = accountSession?.accountId
    var showAccountScreen by key(accountId) { rememberSaveable { mutableStateOf(false) } }
    var trialExpired by remember(accountId, current.trialDeadline) {
        mutableStateOf(accountId == null && System.currentTimeMillis() >= current.trialDeadline)
    }
    var trialDaysRemaining by remember { mutableIntStateOf(0) }

    val scope = rememberCoroutineScope()
    val pendingDeletion = current.account.pendingDeletion
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    WakeServerEffect(lifecycle)

    LaunchedEffect(lifecycle, accountDeletion, pendingDeletion) {

        if (pendingDeletion == null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                accountDeletion.recoverConfirmation()
            }
        }

    }

    if (pendingDeletion != null) {
        PendingDeletionCleanup(pendingDeletion, accountDeletion)
        return
    }

    if (current.account.deletionCompleted) {
        DeletionCompletedDialog(
            onAcknowledge = { scope.launch(Dispatchers.IO) { accountSessionStore.acknowledgeDeletion() } }
        )
    }

    var showDeletion by remember(accountId) { mutableStateOf(false) }
    val deletionRequest = remember(accountId, accountDeletion) { AccountDeletionRequest(accountDeletion, scope) }

    if (showDeletion && accountSession != null) {
        AccountDeletionDialog(
            email = accountSession.email,
            submitting = deletionRequest.submitting,
            error = deletionRequest.error,
            onClearError = deletionRequest::clearError,
            onDismiss = { showDeletion = false },
            onConfirm = { password ->
                deletionRequest.submit(accountSession.accountId, password, onAccepted = { showDeletion = false })
            }
        )
    }

    var signingOut by remember(accountId) { mutableStateOf(false) }
    var signOutFailed by key(accountId) { rememberSaveable { mutableStateOf(false) } }

    fun signOut() {
        val expected = accountSession ?: return

        if (signingOut) return

        signingOut = true
        signOutFailed = false
        scope.launch {
            try {
                val cleared = withContext(Dispatchers.IO) {
                    accountSessionStore.ifCurrent(expected) {
                        accountSessionStore.clear()
                        PomodoroNotificationService.stop(context)
                    } != null
                }
                signOutFailed = !cleared
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                signOutFailed = true
            } finally {
                signingOut = false
            }
        }
    }

    if (signingOut || signOutFailed) {
        SignOutDialog(
            signingOut = signingOut,
            onRetry = ::signOut,
            onDismiss = { signOutFailed = false }
        )
    }

    LaunchedEffect(installationId, accountId, current.trialDeadline) {

        if (accountSession == null) {
            var remainingMillis: Long

            do {
                remainingMillis = (current.trialDeadline - System.currentTimeMillis()).coerceAtLeast(0L)
                trialDaysRemaining = ((remainingMillis + MILLIS_PER_DAY - 1) / MILLIS_PER_DAY).toInt()

                if (remainingMillis > 0L) {
                    delay(minOf(remainingMillis, MILLIS_PER_DAY))
                }
            } while (remainingMillis > 0L)

            PomodoroNotificationService.pauseAndStop(context, installationId)
            trialExpired = true

        }

    }

    if (accountSession == null && (trialExpired || loginRequired || showAccountScreen)) {
        AccountScreen(
            installationId = installationId,
            trialExpired = trialExpired,
            loginRequired = loginRequired,
            onCancel = if (trialExpired || loginRequired) null else {
                {
                    showAccountScreen = false
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        StudyWorkspace(
            installationId = installationId,
            accountSession = accountSession,
            accountSessionStore = accountSessionStore,
            accountDataLink = accountDataLink,
            isInPictureInPictureMode = isInPictureInPictureMode,
            themeMode = themeMode,
            trialDaysRemaining = trialDaysRemaining,
            onPomodoroRunningChange = onPomodoroRunningChange,
            onThemeModeChange = onThemeModeChange,
            language = language,
            onLanguageChange = onLanguageChange,
            onCreateAccount = { showAccountScreen = true },
            onSignOut = ::signOut,
            onDeleteAccount = {
                deletionRequest.clearError()
                showDeletion = true
            }
        )
    }

}

private data class AppAccess(val installationId: String, val trialDeadline: Long, val account: AccountAccess)

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview() {
    StudyTheme {
        StudyApp()
    }
}

@Composable
private fun WakeServerEffect(lifecycle: Lifecycle) {
    // The hosted API sleeps when idle: wake it while the user is still reading the screen.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            withContext(Dispatchers.IO) {
                try {
                    StudyHttpClient().wakeServer()
                } catch (_: IOException) {
                    // The request that needs the server reports its own failure.
                }
            }
        }
    }
}
