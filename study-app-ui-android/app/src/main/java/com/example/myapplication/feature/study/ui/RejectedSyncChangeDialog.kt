package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import com.example.myapplication.feature.study.data.sync.RejectedSyncChange
import com.example.myapplication.feature.study.data.sync.SyncRejection
import com.example.myapplication.feature.study.domain.model.MAX_DESCRIPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.feature.study.domain.model.isValidStudyDescription
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.rememberLocalSaveAction
import com.example.myapplication.ui.design.StudyTextField
import java.time.LocalDate
import java.util.UUID
import org.json.JSONObject

@Composable
fun RejectedSyncChangeDialog(
    rejection: RejectedSyncChange,
    onResolve: suspend (JSONObject?) -> Boolean,
    onDismiss: () -> Unit
) {
    val change = rejection.change
    val entityFields = when (change.entityType) {
        StudyDatabase.STUDY -> listOf(Field.SUBJECT, Field.DATE, Field.DESCRIPTION, Field.DURATION, Field.SESSIONS)
        StudyDatabase.SCHEDULED_STUDY -> listOf(Field.SUBJECT, Field.DATE, Field.SESSIONS, Field.STUDY_MINUTES, Field.BREAK)
        StudyDatabase.FLASHCARD -> listOf(Field.SUBJECT, Field.QUESTION, Field.ANSWER)
        StudyDatabase.REVIEW -> listOf(Field.SUBJECT, Field.DUE_DATE, Field.INTERVAL)
        else -> emptyList()
    }
    val fields = entityFields.takeIf {
        change.operation == StudyDatabase.UPSERT &&
            runCatching { UUID.fromString(change.entityId) }.isSuccess
    }.orEmpty()
    var values by rememberSaveable(change.changeId) {
        mutableStateOf(fields.associateWith { change.payload?.optString(it.key).orEmpty() })
    }
    var confirmDiscard by rememberSaveable(change.changeId) { mutableStateOf(false) }
    val payload = JSONObject()
    val errors = fields.associateWith { field -> field.error(values.getValue(field), change.entityType) }

    fields.forEach { field ->
        val value = values.getValue(field).trim()
        payload.put(field.key, if (field.range == null) value else value.toIntOrNull())
    }

    if (change.entityType == StudyDatabase.REVIEW) {
        payload.put("id", change.entityId)
    }

    // The dialog does not edit the choices of a card, so they go back as they were.
    change.payload?.optJSONArray("wrongOptions")?.takeIf { change.entityType == StudyDatabase.FLASHCARD }?.let {
        payload.put("wrongOptions", it)
    }

    // A short answer summarizes the answer it was written for; an edited answer drops it.
    change.payload
        ?.takeIf { change.entityType == StudyDatabase.FLASHCARD && !it.isNull("shortAnswer") }
        ?.takeIf { it.optString("answer").trim() == payload.optString("answer").trim() }
        ?.let { payload.put("shortAnswer", it.getString("shortAnswer")) }

    // The explanations were written for this question and this answer.
    change.payload
        ?.takeIf { change.entityType == StudyDatabase.FLASHCARD }
        ?.takeIf { original -> listOf("question", "answer").all { original.optString(it).trim() == payload.optString(it).trim() } }
        ?.optJSONArray("explanations")
        ?.let { payload.put("explanations", it) }

    val action = rememberLocalSaveAction(
        save = { onResolve(if (confirmDiscard) null else payload) },
        onSaved = onDismiss
    )

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { if (!action.saving) confirmDiscard = false },
            title = { Text(stringResource(R.string.sync_discard_title)) },
            text = {
                Column {
                    Text(stringResource(if (action.saving) R.string.study_change_saving else R.string.sync_discard_explanation))
                    LocalSaveFeedback(action, R.string.study_change_save_error)
                }
            },
            confirmButton = {
                TextButton(enabled = !action.saving, onClick = action::submit) {
                    Text(stringResource(R.string.sync_discard_title))
                }
            },
            dismissButton = {
                TextButton(enabled = !action.saving, onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!action.saving) onDismiss() },
        title = { Text(stringResource(R.string.sync_rejected_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val type = when (change.entityType) {
                    StudyDatabase.STUDY -> R.string.sync_item_study
                    StudyDatabase.SCHEDULED_STUDY -> R.string.sync_item_schedule
                    StudyDatabase.FLASHCARD -> R.string.sync_item_flashcard
                    StudyDatabase.REVIEW -> R.string.sync_item_review
                    else -> R.string.sync_rejected_title
                }
                Text(stringResource(R.string.sync_rejected_identity, stringResource(type), change.entityId))
                Text(rejection.rejection.message())

                fields.forEach { field ->
                    val error = errors.getValue(field)
                    StudyTextField(
                        value = values.getValue(field),
                        enabled = !action.saving,
                        onValueChange = { values = values + (field to it) },
                        label = stringResource(field.label),
                        isError = error != null,
                        supportingText = error?.message(field),
                        singleLine = field != Field.DESCRIPTION,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                LocalSaveFeedback(action, R.string.sync_rejected_save_error)

                TextButton(enabled = !action.saving, onClick = { confirmDiscard = true }) {
                    Text(stringResource(R.string.sync_discard_title))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = action::submit,
                enabled = !action.saving && fields.isNotEmpty() && errors.values.all { it == null }
            ) { Text(stringResource(if (action.saving) R.string.study_change_saving else R.string.sync_fix_and_retry)) }
        },
        dismissButton = { TextButton(enabled = !action.saving, onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun SyncRejection.message(): String = when (this) {
    SyncRejection.CHANGE_ALREADY_SENT -> stringResource(R.string.sync_rejection_already_sent)
    SyncRejection.INVALID_CHANGE -> stringResource(R.string.sync_rejection_invalid)
    SyncRejection.NOTION_PAGE_LIMIT -> stringResource(R.string.sync_rejection_notion_limit)
    SyncRejection.STUDY_DATE_IN_FUTURE -> stringResource(R.string.sync_rejection_future_date)
}

private enum class Field(val key: String, val label: Int, val range: IntRange? = null) {
    SUBJECT("subject", R.string.sync_field_subject),
    QUESTION("question", R.string.flashcard_question_label),
    ANSWER("answer", R.string.flashcard_answer_label),
    DESCRIPTION("description", R.string.sync_field_summary),
    DATE("date", R.string.sync_field_date),
    DUE_DATE("dueDate", R.string.sync_field_due_date),
    DURATION("durationMinutes", R.string.sync_field_duration, 1..MAX_TIMER_MINUTES),
    SESSIONS("sessionCount", R.string.sync_field_sessions, 1..Int.MAX_VALUE),
    STUDY_MINUTES("studyMinutes", R.string.sync_field_study_minutes, 1..MAX_TIMER_MINUTES),
    BREAK("breakMinutes", R.string.sync_field_break_minutes, 1..MAX_TIMER_MINUTES),
    INTERVAL("intervalIndex", R.string.sync_field_interval, 0..3);

    fun error(input: String, entityType: String): FieldError? {
        val value = input.trim()
        return when (this) {
            SUBJECT -> FieldError.SUBJECT.takeUnless {
                isValidStudySubject(value) && (entityType != StudyDatabase.FLASHCARD || '\u0000' !in value)
            }
            QUESTION, ANSWER -> FieldError.CARD_TEXT.takeIf {
                value.isBlank() || '\u0000' in value || value.length > (if (this == QUESTION) 500 else 2000)
            }
            DESCRIPTION -> FieldError.DESCRIPTION.takeIf { !isValidStudyDescription(value) }
            DATE, DUE_DATE -> {
                val date = runCatching { LocalDate.parse(value) }.getOrNull()

                when {
                    date == null -> FieldError.DATE
                    entityType == StudyDatabase.STUDY && date > LocalDate.now() -> FieldError.FUTURE
                    else -> null
                }

            }
            else -> FieldError.NUMBER.takeUnless { value.toIntOrNull() in requireNotNull(this.range) }
        }
    }
}

private enum class FieldError {
    SUBJECT, DESCRIPTION, DATE, FUTURE, NUMBER, CARD_TEXT;

    @Composable
    fun message(field: Field): String = when (this) {
        CARD_TEXT -> stringResource(R.string.flashcard_text_limit, if (field == Field.QUESTION) 500 else 2000)
        SUBJECT -> stringResource(R.string.study_subject_limit, MAX_SUBJECT_LENGTH)
        DESCRIPTION -> stringResource(R.string.study_description_limit, MAX_DESCRIPTION_LENGTH)
        DATE -> stringResource(R.string.sync_date_format)
        FUTURE -> stringResource(R.string.sync_study_date_future)
        NUMBER -> {
            val range = requireNotNull(field.range)

            if (field == Field.SESSIONS) {
                stringResource(R.string.sync_sessions_positive)
            } else {
                stringResource(R.string.sync_number_range, range.first, range.last)
            }

        }
    }
}
