package com.example.myapplication.feature.study.ui

import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.components.SurfaceCard
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.ui.components.keepVisibleWhileTyping
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.repository.StudyRepository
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
fun ScheduleStudyScreen(
    studyRepository: StudyRepository,
    initialSubject: String = "",
    onBack: () -> Unit,
    onSchedule: suspend (ScheduledStudy) -> Boolean,
    onScheduled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val existingSubjects = (
        studyRepository.all().map { it.subject } +
            studyRepository.scheduled().map { it.subject }
        )
        .distinctBy { it.lowercase(Locale.ROOT) }
        .sorted()
    val locale = LocalConfiguration.current.locales[0]
    val scheduledId = rememberSaveable { UUID.randomUUID().toString() }
    var subject by rememberSaveable { mutableStateOf(initialSubject) }
    var studyMinutesText by rememberSaveable { mutableStateOf("25") }
    var breakMinutesText by rememberSaveable { mutableStateOf("5") }
    var sessionsText by rememberSaveable { mutableStateOf("4") }
    var selectedDateMillis by rememberSaveable {
        mutableStateOf(LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    }
    var showSubjects by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val selectedDate = Instant.ofEpochMilli(selectedDateMillis)
        .atZone(ZoneOffset.UTC)
        .toLocalDate()
    val studyMinutes = studyMinutesText.toIntOrNull()
    val breakMinutes = breakMinutesText.toIntOrNull()
    val sessions = sessionsText.toIntOrNull()
    val scheduledStudy = when {
        !isValidStudySubject(subject.trim()) -> null
        selectedDate < LocalDate.now() -> null
        studyMinutes == null || studyMinutes !in 1..MAX_TIMER_MINUTES -> null
        breakMinutes == null || breakMinutes !in 1..MAX_TIMER_MINUTES -> null
        sessions == null || sessions <= 0 -> null
        else -> ScheduledStudy(
            date = selectedDate,
            subject = subject.trim(),
            sessionCount = sessions,
            studyMinutes = studyMinutes,
            breakMinutes = breakMinutes,
            id = scheduledId
        )
    }

    val saveAction = rememberLocalSaveAction(
        save = { scheduledStudy?.let { onSchedule(it) } == true },
        onSaved = onScheduled
    )
    val saving = saveAction.saving

    BackHandler(enabled = saving) {}

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDateMillis,
            selectableDates = FutureStudyDates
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
            DatePicker(
                state = datePickerState,
                title = null
            )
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
                text = stringResource(R.string.schedule_study_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp
        ) {
            Column(modifier = Modifier.padding(MaterialTheme.spacing.large)) {
                Text(
                    text = stringResource(R.string.schedule_details_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                StudyTextField(
                    value = selectedDate.format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy", locale)
                    ),
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    fieldModifier = Modifier.keepVisibleWhileTyping(),
                    readOnly = true,
                    enabled = !saving,
                    label = stringResource(R.string.scheduled_study_date),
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
                    value = subject,
                    enabled = !saving,
                    onValueChange = { subject = it },
                    isError = subject.trim().length > MAX_SUBJECT_LENGTH,
                    modifier = Modifier.fillMaxWidth(),
                    fieldModifier = Modifier.keepVisibleWhileTyping(),
                    label = stringResource(R.string.schedule_subject_prompt),
                    placeholder = stringResource(R.string.subject_example),
                    trailingIcon = {

                        if (existingSubjects.isNotEmpty()) {
                            IconButton(onClick = { showSubjects = true }, enabled = !saving) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = stringResource(R.string.select_existing_subject)
                                )
                            }
                            DropdownMenu(
                                expanded = showSubjects,
                                onDismissRequest = { showSubjects = false }
                            ) {

                                existingSubjects.forEach { existingSubject ->
                                    DropdownMenuItem(
                                        text = { Text(existingSubject) },
                                        onClick = {
                                            subject = existingSubject
                                            showSubjects = false
                                        }
                                    )
                                }

                            }
                        }

                    },
                    supportingText = if (subject.trim().length > MAX_SUBJECT_LENGTH) {
                                stringResource(R.string.study_subject_limit, MAX_SUBJECT_LENGTH)
                            } else {
                                stringResource(R.string.schedule_new_subject_hint)
                            },
                    singleLine = true
                )
            }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp
        ) {
            Column(modifier = Modifier.padding(MaterialTheme.spacing.large)) {
                Text(
                    text = stringResource(R.string.configuration),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                ) {
                    NumberInputField(
                        label = stringResource(R.string.study_duration_short),
                        value = studyMinutesText,
                        enabled = !saving,
                        onValueChange = { studyMinutesText = it },
                        modifier = Modifier.weight(1f)
                    )
                    NumberInputField(
                        label = stringResource(R.string.break_duration_short),
                        value = breakMinutesText,
                        enabled = !saving,
                        onValueChange = { breakMinutesText = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                NumberInputField(
                    label = stringResource(R.string.number_of_sessions),
                    value = sessionsText,
                    enabled = !saving,
                    onValueChange = { sessionsText = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        LocalSaveFeedback(saveAction, R.string.schedule_study_save_error)

        PrimaryButton(
            onClick = saveAction::submit,
            modifier = Modifier.fillMaxWidth(),
            enabled = !saving && scheduledStudy != null
        ) {
            Text(stringResource(when {
                saving -> R.string.study_change_saving
                saveAction.failed -> R.string.try_again
                else -> R.string.schedule_study
            }))
        }
    }
}

private object FutureStudyDates : androidx.compose.material3.SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() >= LocalDate.now()

    override fun isSelectableYear(year: Int): Boolean = year >= LocalDate.now().year
}
