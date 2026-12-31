package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.data.sync.refusedStatusCode
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.tabularNumbers

@Composable
private fun SyncNotice(
    text: String,
    isError: Boolean,
    pendingCount: Int? = null,
    onClick: (() -> Unit)? = null,
    retryLabel: String? = null,
    onRetry: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val container = if (isError) colors.errorContainer else colors.primaryContainer
    val content = if (isError) colors.error else colors.onPrimaryContainer
    val clickable = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .clip(MaterialTheme.shapes.small)
            .background(container)
            .then(clickable)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BadgedBox(
            badge = {

                if (pendingCount != null) {
                    Badge(containerColor = colors.primary, contentColor = colors.onPrimary) {
                        Text(pendingCount.toString(), style = StudyTextStyles.tag.tabularNumbers)
                    }
                }

            }
        ) {
            Icon(
                imageVector = if (isError) Icons.Outlined.CloudOff else Icons.Outlined.CloudUpload,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(text, modifier = Modifier.weight(1f), style = StudyTextStyles.secondary, color = content)

        if (retryLabel != null) {
            QuietButton(retryLabel, onClick = onRetry, contentColor = content)
        }

    }
}

@Composable
internal fun SyncNotices(
    hasRejection: Boolean,
    hasConflict: Boolean,
    showProgress: Boolean,
    refreshFailed: Boolean,
    running: Boolean,
    workPending: Boolean,
    error: String?,
    pending: Int,
    signedIn: Boolean,
    onOpenRejection: () -> Unit,
    onOpenConflict: () -> Unit,
    onRetryRefresh: () -> Unit,
    onRetrySync: () -> Unit
) {
    if (hasRejection) {
        SyncNotice(
            text = stringResource(R.string.sync_rejected_banner),
            isError = true,
            onClick = onOpenRejection
        )
    }

    if (hasConflict && !hasRejection) {
        SyncNotice(
            text = stringResource(R.string.sync_error_label, stringResource(R.string.sync_error_conflict)),
            isError = true,
            onClick = onOpenConflict
        )
    }

    if (showProgress && !hasRejection && !hasConflict) {
        val refusedCode = refusedStatusCode(error)
        val message = when {
            refreshFailed -> stringResource(R.string.sync_status_load_error)
            running -> stringResource(R.string.sync_running)
            error == StudySyncWorker.AUTH_REQUIRED_STATUS ->
                stringResource(R.string.sync_error_auth_required)
            error == StudySyncWorker.UNKNOWN_DATA_STATUS ->
                stringResource(R.string.sync_error_unknown_data)
            error == StudySyncWorker.RETRY_STATUS ->
                stringResource(R.string.sync_error_auto_retry)
            refusedCode != null ->
                stringResource(R.string.sync_error_label, stringResource(R.string.sync_error_refused, refusedCode))
            error != null && error != StudySyncWorker.CONFLICT_STATUS ->
                stringResource(R.string.sync_error_label, error)
            pending > 0 && !signedIn ->
                pluralStringResource(R.plurals.sync_pending_trial, pending, pending)
            pending > 0 -> pluralStringResource(R.plurals.sync_pending, pending, pending)
            else -> null
        }
        val canRetrySync = !workPending && error != null &&
            error != StudySyncWorker.CONFLICT_STATUS &&
            error != StudySyncWorker.AUTH_REQUIRED_STATUS &&
            error != StudySyncWorker.RETRY_STATUS && signedIn

        if (message != null) {
            SyncNotice(
                text = message,
                isError = refreshFailed || (error != null && error != StudySyncWorker.RETRY_STATUS),
                pendingCount = pending.takeIf { it > 0 && !refreshFailed && error == null },
                retryLabel = stringResource(R.string.try_again).takeIf { refreshFailed || canRetrySync },
                onRetry = {
                    if (refreshFailed) {
                        onRetryRefresh()
                    } else if (error != null) {
                        onRetrySync()
                    }
                }
            )
        }

    }
}
