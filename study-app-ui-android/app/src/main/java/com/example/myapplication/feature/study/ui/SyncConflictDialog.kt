package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.rememberLocalSaveAction
import org.json.JSONObject

@Composable
fun SyncConflictDialog(
    conflict: PendingSyncConflict,
    onResolve: suspend (keepServer: Boolean) -> Boolean
) {
    var keepServer by rememberSaveable { mutableStateOf(false) }
    val action = rememberLocalSaveAction(save = { onResolve(keepServer) }, onSaved = {})
    fun resolve(useServer: Boolean) {

        if (action.saving) return

        keepServer = useServer
        action.submit()
    }

    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.sync_conflict_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(if (action.saving) R.string.study_change_saving else R.string.sync_conflict_description))

                LocalSaveFeedback(action, R.string.sync_conflict_save_error)

                ConflictVersionCard(
                    title = stringResource(R.string.sync_conflict_server_version),
                    operation = conflict.serverOperation,
                    payload = conflict.serverPayload,
                    entityType = conflict.entityType
                )
                ConflictVersionCard(
                    title = stringResource(R.string.sync_conflict_local_version),
                    operation = conflict.localOperation,
                    payload = conflict.localPayload,
                    entityType = conflict.entityType
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !action.saving, onClick = { resolve(true) }) {
                Text(stringResource(R.string.sync_conflict_keep_server))
            }
        },
        dismissButton = {
            TextButton(enabled = !action.saving && !(conflict.entityType == StudyDatabase.FLASHCARD &&
                    conflict.serverOperation == StudyDatabase.DELETE), onClick = { resolve(false) }) {
                Text(stringResource(R.string.sync_conflict_keep_local))
            }
        }
    )
}

@Composable
private fun ConflictVersionCard(
    title: String,
    operation: String,
    payload: JSONObject?,
    entityType: String
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)

            if (operation == StudyDatabase.DELETE || payload == null) {
                Text(stringResource(R.string.sync_conflict_deleted))
            } else {
                ConflictFields(entityType, payload)
            }

        }
    }
}

@Composable
private fun ConflictFields(entityType: String, payload: JSONObject) {

    val fields = when (entityType) {
        StudyDatabase.STUDY -> listOf(
            stringResource(R.string.sync_field_subject) to payload.optString("subject"),
            stringResource(R.string.sync_field_date) to payload.optString("date"),
            stringResource(R.string.sync_field_summary) to payload.optString("description"),
            stringResource(R.string.sync_field_duration) to payload.optInt("durationMinutes").toString(),
            stringResource(R.string.sync_field_sessions) to payload.optInt("sessionCount").toString()
        )
        StudyDatabase.SCHEDULED_STUDY -> listOf(
            stringResource(R.string.sync_field_subject) to payload.optString("subject"),
            stringResource(R.string.sync_field_date) to payload.optString("date"),
            stringResource(R.string.sync_field_sessions) to payload.optInt("sessionCount").toString(),
            stringResource(R.string.sync_field_study_minutes) to payload.optInt("studyMinutes").toString(),
            stringResource(R.string.sync_field_break_minutes) to payload.optInt("breakMinutes").toString()
        )
        StudyDatabase.FLASHCARD -> listOf(
            stringResource(R.string.sync_field_subject) to payload.optString("subject"),
            stringResource(R.string.flashcard_question_label) to payload.optString("question"),
            stringResource(R.string.flashcard_answer_label) to payload.optString("answer"),
            stringResource(R.string.flashcard_short_answer_label) to
                (if (payload.isNull("shortAnswer")) "" else payload.optString("shortAnswer")),
            stringResource(R.string.flashcard_choices_label) to payload.optJSONArray("wrongOptions")
                ?.let { options -> (0 until options.length()).joinToString(" · ") { options.optString(it) } }
                .orEmpty(),
            stringResource(R.string.flashcard_explanations_label) to payload.optJSONArray("explanations")
                ?.let { texts -> (0 until texts.length()).joinToString(" · ") { texts.optString(it) } }
                .orEmpty()
        ).filter { it.second.isNotEmpty() }
        StudyDatabase.REVIEW -> listOf(
            stringResource(R.string.sync_field_subject) to payload.optString("subject"),
            stringResource(R.string.sync_field_due_date) to payload.optString("dueDate"),
            stringResource(R.string.sync_field_interval) to payload.optInt("intervalIndex").toString()
        )
        else -> listOf("" to payload.toString())
    }

    fields.forEach { (label, value) ->
        Text("$label: $value", style = MaterialTheme.typography.bodySmall)
    }
}
