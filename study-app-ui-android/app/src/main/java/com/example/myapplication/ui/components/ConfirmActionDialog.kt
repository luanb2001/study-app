package com.example.myapplication.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R

@Composable
fun ConfirmActionDialog(
    titleResource: Int,
    messageResource: Int,
    confirmResource: Int,
    onConfirm: suspend () -> Boolean,
    onDismiss: () -> Unit,
    message: String? = null
) {
    val saveAction = rememberLocalSaveAction(save = onConfirm, onSaved = onDismiss)
    AlertDialog(
        onDismissRequest = {
            if (!saveAction.saving) onDismiss()
        },
        title = { Text(stringResource(titleResource)) },
        text = {
            Column {
                Text(message ?: stringResource(messageResource))
                LocalSaveFeedback(saveAction, R.string.study_change_save_error)
            }
        },
        confirmButton = {
            TextButton(onClick = saveAction::submit, enabled = !saveAction.saving) {
                Text(stringResource(when {
                    saveAction.saving -> R.string.study_change_saving
                    saveAction.failed -> R.string.try_again
                    else -> confirmResource
                }))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saveAction.saving) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
