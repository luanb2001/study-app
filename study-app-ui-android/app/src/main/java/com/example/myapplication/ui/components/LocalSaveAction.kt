package com.example.myapplication.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

internal class LocalSaveAction {
    var saving by mutableStateOf(false)
        private set

    var failed by mutableStateOf(false)
        private set

    fun submit() {

        if (this.saving) return

        this.failed = false
        this.saving = true
    }

    fun finish(success: Boolean) {
        this.saving = false
        this.failed = !success
    }

    companion object {
        val Saver = listSaver<LocalSaveAction, Boolean>(
            save = { listOf(it.saving, it.failed) },
            restore = { values ->
                LocalSaveAction().apply {
                    this.saving = values[0]
                    this.failed = values[1]
                }
            }
        )
    }
}

@Composable
internal fun rememberLocalSaveAction(
    save: suspend () -> Boolean,
    onSaved: () -> Unit
): LocalSaveAction {
    val action = rememberSaveable(saver = LocalSaveAction.Saver) { LocalSaveAction() }

    LaunchedEffect(action.saving) {

        if (!action.saving) return@LaunchedEffect

        val success = save()
        action.finish(success)

        if (success) onSaved()

    }

    return action
}

@Composable
internal fun LocalSaveFeedback(action: LocalSaveAction, errorResource: Int) {

    if (action.saving) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }

    if (action.failed) {
        Text(stringResource(errorResource), color = MaterialTheme.colorScheme.error)
    }

}
