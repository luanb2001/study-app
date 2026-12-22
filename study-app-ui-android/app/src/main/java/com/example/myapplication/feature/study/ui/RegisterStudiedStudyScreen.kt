package com.example.myapplication.feature.study.ui

import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.design.PrimaryButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.ui.components.keepVisibleWhileTyping
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.feature.study.domain.model.MAX_DESCRIPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import com.example.myapplication.feature.study.domain.model.isValidStudyDescription
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.NumberInputField
import com.example.myapplication.ui.components.rememberLocalSaveAction
import com.example.myapplication.ui.theme.spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

@Composable
fun RegisterStudiedStudyScreen(
    initialSubject: String = "",
    onBack: () -> Unit,
    onRegisterStudy: suspend (StudyEntry) -> Boolean,
    onRegistered: () -> Unit,
    modifier: Modifier = Modifier
) {
    val entryId = rememberSaveable { UUID.randomUUID().toString() }
    var subject by rememberSaveable { mutableStateOf(initialSubject) }
    var summary by rememberSaveable { mutableStateOf("") }
    var sessionsText by rememberSaveable { mutableStateOf("1") }
    var durationText by rememberSaveable { mutableStateOf("") }
    var selectedDateMillis by rememberSaveable {
        mutableStateOf(LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val selectedDate = Instant.ofEpochMilli(selectedDateMillis)
        .atZone(ZoneOffset.UTC)
        .toLocalDate()
    val sessions = sessionsText.toIntOrNull()
    val duration = durationText.toIntOrNull()
    val studyToRegister = when {
        !isValidStudySubject(subject.trim()) -> null
        !isValidStudyDescription(summary.trim()) -> null
        sessions == null || sessions <= 0 -> null
        duration == null || duration !in 1..MAX_TIMER_MINUTES -> null
        selectedDate > LocalDate.now() -> null
        else -> StudyEntry(
            date = selectedDate,
            subject = subject.trim(),
            description = summary.trim(),
            durationMinutes = duration,
            sessionCount = sessions,
            id = entryId
        )
    }

    val saveAction = rememberLocalSaveAction(
        save = { studyToRegister?.let { onRegisterStudy(it) } == true },
        onSaved = onRegistered
    )
    val saving = saveAction.saving

    BackHandler(enabled = saving) {}

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDateMillis,
            selectableDates = PastOrTodayStudyDates
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState, title = null)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()).padding(bottom = LocalFloatingBarClearance.current)
            .padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.Top
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.back),
                onClick = onBack,
                enabled = !saving
            )
            Text(
                text = stringResource(R.string.register_studied_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        StudyTextField(
            value = subject,
            enabled = !saving,
            onValueChange = { subject = it },
            isError = subject.trim().length > MAX_SUBJECT_LENGTH,
            supportingText = (stringResource(R.string.study_subject_limit, MAX_SUBJECT_LENGTH)).takeIf { subject.trim().length > MAX_SUBJECT_LENGTH },
            modifier = Modifier.fillMaxWidth(),
            fieldModifier = Modifier.keepVisibleWhileTyping(),
            label = stringResource(R.string.study_prompt),
            placeholder = stringResource(R.string.subject_example),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        StudyTextField(
            value = selectedDate.format(
                DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))
            ),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            fieldModifier = Modifier.keepVisibleWhileTyping(),
            readOnly = true,
            enabled = !saving,
            label = stringResource(R.string.study_date),
            trailingIcon = {
                IconButton(onClick = { showDatePicker = true }, enabled = !saving) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = stringResource(R.string.select_study_date)
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        StudyTextField(
            value = summary,
            enabled = !saving,
            onValueChange = { summary = it },
            isError = !isValidStudyDescription(summary.trim()),
            supportingText = (stringResource(R.string.study_description_limit, MAX_DESCRIPTION_LENGTH)).takeIf { !isValidStudyDescription(summary.trim()) },
            modifier = Modifier.fillMaxWidth(),
            fieldModifier = Modifier.keepVisibleWhileTyping(),
            label = stringResource(R.string.study_summary),
            placeholder = stringResource(R.string.register_study_summary_hint),
            minLines = 3
        )

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        NumberInputField(
            value = sessionsText,
            enabled = !saving,
            onValueChange = { sessionsText = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.number_of_sessions)
        )

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        NumberInputField(
            value = durationText,
            enabled = !saving,
            onValueChange = { durationText = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.total_study_duration)
        )

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        LocalSaveFeedback(saveAction, R.string.register_study_save_error)

        PrimaryButton(
            onClick = saveAction::submit,
            modifier = Modifier.fillMaxWidth(),
            enabled = !saving && studyToRegister != null
        ) {
            Text(stringResource(when {
                saving -> R.string.register_study_saving
                saveAction.failed -> R.string.try_again
                else -> R.string.register_study
            }))
        }
    }
}

private object PastOrTodayStudyDates : androidx.compose.material3.SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC)
            .toLocalDate() <= LocalDate.now()

    override fun isSelectableYear(year: Int): Boolean = year <= LocalDate.now().year
}
