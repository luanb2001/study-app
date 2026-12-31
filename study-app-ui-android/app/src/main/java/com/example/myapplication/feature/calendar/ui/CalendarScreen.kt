package com.example.myapplication.feature.calendar.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.ui.components.ConfirmActionDialog
import com.example.myapplication.ui.design.FloatingTextButton
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing
import java.time.LocalDate

@Composable
fun CalendarScreen(
    studyRepository: StudyRepository,
    modifier: Modifier = Modifier,
    onScheduleStudy: () -> Unit = {},
    onDeleteStudy: suspend (String) -> Boolean,
    onCancelScheduledStudy: suspend (String) -> Boolean,
    onRescheduleReview: suspend (String, LocalDate) -> Boolean
) {
    val today = LocalDate.now()
    var displayedMonthValue by rememberSaveable {
        mutableStateOf(today.withDayOfMonth(1).toString())
    }
    val month = LocalDate.parse(displayedMonthValue)
    val currentMonth = today.withDayOfMonth(1)
    var selectedDateValue by rememberSaveable { mutableStateOf(today.toString()) }
    var studyPendingDeletion by rememberSaveable { mutableStateOf<String?>(null) }
    var schedulePendingCancellation by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedDate = LocalDate.parse(selectedDateValue)
    val studyRecords = studyRepository.all().groupBy { it.date }
    val scheduledRecords = studyRepository.scheduled().groupBy { it.date }
    val reviewRecords = studyRepository.reviewSchedules().groupBy { it.dueDate }
    val weekdays = listOf(
        stringResource(R.string.calendar_weekday_monday),
        stringResource(R.string.calendar_weekday_tuesday),
        stringResource(R.string.calendar_weekday_wednesday),
        stringResource(R.string.calendar_weekday_thursday),
        stringResource(R.string.calendar_weekday_friday),
        stringResource(R.string.calendar_weekday_saturday),
        stringResource(R.string.calendar_weekday_sunday)
    )
    val changeMonth: (Long) -> Unit = { monthOffset ->
        val updatedMonth = month.plusMonths(monthOffset)
        displayedMonthValue = updatedMonth.toString()
        selectedDateValue = updatedMonth
            .withDayOfMonth(minOf(selectedDate.dayOfMonth, updatedMonth.lengthOfMonth()))
            .toString()
    }

    studyPendingDeletion?.let { studyId ->
        ConfirmActionDialog(
            titleResource = R.string.delete_study_title,
            messageResource = R.string.delete_study_confirmation,
            confirmResource = R.string.delete,
            onConfirm = { onDeleteStudy(studyId) },
            onDismiss = { studyPendingDeletion = null }
        )
    }

    schedulePendingCancellation?.let { studyId ->
        ConfirmActionDialog(
            titleResource = R.string.cancel_scheduled_study_title,
            messageResource = R.string.cancel_scheduled_study_confirmation,
            confirmResource = R.string.cancel_schedule,
            onConfirm = { onCancelScheduledStudy(studyId) },
            onDismiss = { schedulePendingCancellation = null }
        )
    }

    val barClearance = LocalFloatingBarClearance.current

    Box(modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.spacing.large)
            .padding(top = MaterialTheme.spacing.large, bottom = barClearance + FAB_CLEARANCE)
    ) {
        Text(
            text = stringResource(R.string.calendar_study_entries),
            modifier = Modifier.semantics { heading() },
            style = StudyTextStyles.screenTitle,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        CalendarMonthCard(
            month = month,
            selectedDate = selectedDate,
            today = today,
            weekdays = weekdays,
            studyRecords = studyRecords,
            scheduledRecords = scheduledRecords,
            reviewRecords = reviewRecords,
            onPreviousMonth = { changeMonth(-1) },
            onNextMonth = { changeMonth(1) },
            onSelectDate = { selectedDateValue = it.toString() }
        )

        CalendarLegend()

        Spacer(modifier = Modifier.height(12.dp))
        CalendarSelectedDayCard(
            selectedDate = selectedDate,
            studies = studyRecords[selectedDate].orEmpty(),
            scheduledStudies = scheduledRecords[selectedDate].orEmpty(),
            reviews = reviewRecords[selectedDate].orEmpty(),
            onDeleteStudy = { studyPendingDeletion = it.id },
            onCancelScheduledStudy = { schedulePendingCancellation = it.id },
            onRescheduleReview = onRescheduleReview
        )

        if (month == currentMonth && selectedDate != today) {
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
            val todayStudies = studyRecords[today].orEmpty()
            Text(
                text = if (todayStudies.isEmpty()) {
                    stringResource(R.string.calendar_today_not_studied)
                } else {
                    stringResource(
                        R.string.calendar_today_studied,
                        todayStudies.joinToString { it.subject }
                    )
                },
                modifier = Modifier.padding(horizontal = 4.dp),
                style = StudyTextStyles.secondary,
                color = if (todayStudies.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        }

    }

    FloatingTextButton(
        text = stringResource(R.string.schedule_study_short),
        onClick = onScheduleStudy,
        icon = Icons.Outlined.Add,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = MaterialTheme.spacing.large, bottom = barClearance + MaterialTheme.spacing.large)
    )
    }
}

private val FAB_CLEARANCE = 72.dp
