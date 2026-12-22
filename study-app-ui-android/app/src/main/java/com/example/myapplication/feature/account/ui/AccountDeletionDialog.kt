package com.example.myapplication.feature.account.ui

import com.example.myapplication.ui.design.StudyTextField
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.myapplication.R

@Composable
internal fun AccountDeletionDialog(
    email: String,
    submitting: Boolean,
    @StringRes error: Int?,
    onClearError: () -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var typedWord by remember { mutableStateOf("") }
    val confirmationWord = stringResource(R.string.account_delete_word)
    val wordMatches = isDeletionWordTyped(typedWord, confirmationWord)
    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text(stringResource(R.string.account_delete)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.account_delete_warning, email))
                Text(
                    text = stringResource(R.string.account_delete_type_word_instructions, confirmationWord),
                    fontWeight = FontWeight.SemiBold
                )
                StudyTextField(
                    value = typedWord,
                    onValueChange = { typedWord = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.account_delete_word_label, confirmationWord),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false
                    ),
                    singleLine = true,
                    enabled = !submitting
                )
                StudyTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        onClearError()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.account_current_password),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = !submitting
                )
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting && wordMatches && password.isNotBlank() && password.length in 8..72 &&
                    password.toByteArray(Charsets.UTF_8).size <= 72,
                onClick = {
                    onConfirm(password)
                    password = ""
                }
            ) {
                Text(
                    stringResource(if (submitting) R.string.account_deleting else R.string.account_delete_confirm),
                    color = if (submitting || !wordMatches) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

internal fun isDeletionWordTyped(typed: String, word: String): Boolean =
    typed.trim().equals(word, ignoreCase = true)
