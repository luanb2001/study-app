package com.example.myapplication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.myapplication.feature.account.data.AccountDeletion
import com.example.myapplication.feature.account.data.AccountDeletionError
import com.example.myapplication.ui.design.PrimaryButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun LocalDataStatus(loadingMessage: Int, errorMessage: Int?, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (errorMessage == null) {
            CircularProgressIndicator()
            Text(stringResource(loadingMessage))
        } else {
            Text(stringResource(errorMessage))
            PrimaryButton(stringResource(R.string.try_again), onClick = onRetry)
        }
    }
}

@Composable
internal fun PendingDeletionCleanup(pendingDeletion: String, accountDeletion: AccountDeletion) {
    var cleanupAttempt by remember(pendingDeletion) { mutableIntStateOf(0) }
    var cleanupFailed by remember(pendingDeletion) { mutableStateOf(false) }

    LaunchedEffect(pendingDeletion, cleanupAttempt) {
        try {
            accountDeletion.finishPending()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            cleanupFailed = true
        }
    }
    LocalDataStatus(
        loadingMessage = R.string.account_delete_cleaning,
        errorMessage = R.string.account_delete_cleanup_error.takeIf { cleanupFailed },
        onRetry = {
            cleanupFailed = false
            cleanupAttempt++
        }
    )
}

@Composable
internal fun DeletionCompletedDialog(onAcknowledge: () -> Unit) {
    AlertDialog(
        onDismissRequest = onAcknowledge,
        title = { Text(stringResource(R.string.account_delete_completed)) },
        text = { Text(stringResource(R.string.account_delete_completed_details)) },
        confirmButton = {
            TextButton(onClick = onAcknowledge) { Text(stringResource(R.string.account_delete_done)) }
        }
    )
}

@Composable
internal fun SignOutDialog(signingOut: Boolean, onRetry: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!signingOut) onDismiss() },
        text = {
            Text(stringResource(if (signingOut) R.string.account_signing_out else R.string.account_sign_out_error))
        },
        confirmButton = {
            if (!signingOut) {
                TextButton(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
            }
        },
        dismissButton = {
            if (!signingOut) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}

internal class AccountDeletionRequest(
    private val accountDeletion: AccountDeletion,
    private val coroutineScope: CoroutineScope
) {
    var submitting by mutableStateOf(false)
        private set
    var error by mutableStateOf<Int?>(null)
        private set

    fun clearError() {
        this.error = null
    }

    fun submit(accountId: String, password: String, onAccepted: () -> Unit) {

        if (this.submitting) return

        this.submitting = true
        this.error = null
        this.coroutineScope.launch {
            try {
                val result = this@AccountDeletionRequest.accountDeletion.request(accountId, password)
                error = when (result) {
                    AccountDeletionError.PASSWORD -> R.string.account_delete_wrong_password
                    AccountDeletionError.SESSION -> R.string.account_delete_session_error
                    AccountDeletionError.RATE_LIMIT -> R.string.account_rate_limited
                    AccountDeletionError.REMOTE -> R.string.account_delete_remote_error
                    AccountDeletionError.CONNECTION -> R.string.account_delete_connection_error
                    null -> null
                }

                if (result == null) onAccepted()

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = R.string.account_delete_cleanup_error
            } finally {
                submitting = false
            }
        }
    }
}
