package com.example.myapplication.feature.calendar.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.dateFormatter
import com.example.myapplication.ui.components.rememberLocalSaveAction
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun CalendarSelectedDayCard(
    selectedDate: LocalDate,
    studies: List<StudyEntry>,
    scheduledStudies: List<ScheduledStudy>,
    reviews: List<ReviewSchedule>,
    onDeleteStudy: (StudyEntry) -> Unit,
    onCancelScheduledStudy: (ScheduledStudy) -> Unit,
    onRescheduleReview: suspend (String, LocalDate) -> Boolean
) {
    SurfaceCard {
        Column {
            Text(
                text = stringResource(
                    R.string.calendar_selected_day,
                    selectedDate.format(dateFormatter(R.string.date_format_numeric))
                ),
                modifier = Modifier.semantics { heading() },
                style = StudyTextStyles.cardTitle,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

            if (studies.isEmpty() && scheduledStudies.isEmpty() && reviews.isEmpty()) {
                Text(
                    text = stringResource(R.string.calendar_no_studies),
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {

                studies.forEach { study ->
                    CalendarStudyEntryRow(
                        study = study,
                        onDelete = { onDeleteStudy(study) }
                    )
                }

            }

            if (scheduledStudies.isNotEmpty()) {
                CalendarSectionTitle(title = R.string.scheduled_studies, marker = scheduledMarker())

                scheduledStudies.forEach { study ->
                    ScheduledStudyRow(
                        study = study,
                        onCancel = { onCancelScheduledStudy(study) }
                    )
                }

            }

            if (reviews.isNotEmpty()) {
                CalendarSectionTitle(title = R.string.calendar_scheduled_reviews, marker = reviewMarker())

                reviews.forEach { review ->
                    key(review.id) {
                        ReviewScheduleRow(
                            review = review,
                            onReschedule = { date -> onRescheduleReview(review.id, date) }
                        )
                    }
                }

            }

        }
    }
}

@Composable
private fun CalendarStudyEntryRow(
    study: StudyEntry,
    onDelete: () -> Unit
) {
    DayItem(
        title = study.subject,
        detail = stringResource(R.string.calendar_study_duration, study.durationMinutes),
        marker = studyMarker(),
        actionIcon = Icons.Outlined.Delete,
        actionDescription = stringResource(R.string.delete_study_accessibility, study.subject),
        actionColor = MaterialTheme.colorScheme.error,
        onAction = onDelete
    )
}

@Composable
private fun CalendarSectionTitle(title: Int, marker: Color) {
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
    Text(
        text = stringResource(title),
        modifier = Modifier.semantics { heading() },
        style = StudyTextStyles.label,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
}

@Composable
private fun ReviewScheduleRow(
    review: ReviewSchedule,
    onReschedule: suspend (LocalDate) -> Boolean
) {
    var showDatePicker by rememberSaveable(review.id) { mutableStateOf(false) }
    val dateFormatter = dateFormatter(R.string.date_format_numeric)

    DayItem(
        title = review.subject,
        detail = review.dueDate.format(dateFormatter),
        marker = reviewMarker(),
        actionIcon = Icons.Outlined.EditCalendar,
        actionDescription = stringResource(R.string.reschedule_review_accessibility, review.subject),
        actionColor = MaterialTheme.colorScheme.primary,
        onAction = { showDatePicker = true }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = review.dueDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
            selectableDates = FutureReviewDates
        )
        val newDate = datePickerState.selectedDateMillis?.let {
            Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
        }?.takeUnless { it.isBefore(LocalDate.now()) }
        val saveAction = rememberLocalSaveAction(
            save = { newDate?.let { onReschedule(it) } == true },
            onSaved = { showDatePicker = false }
        )
        DatePickerDialog(
            onDismissRequest = {
                if (!saveAction.saving) showDatePicker = false
            },
            confirmButton = {
                TextButton(onClick = saveAction::submit, enabled = !saveAction.saving && newDate != null) {
                    Text(stringResource(when {
                        saveAction.saving -> R.string.study_change_saving
                        saveAction.failed -> R.string.try_again
                        else -> R.string.confirm
                    }))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }, enabled = !saveAction.saving) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            Column {

                if (!saveAction.saving) {
                    DatePicker(state = datePickerState, title = null)
                }

                Box(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.large)) {
                    LocalSaveFeedback(saveAction, R.string.study_change_save_error)
                }
            }
        }
    }

}

private object FutureReviewDates : androidx.compose.material3.SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() >= LocalDate.now()

    override fun isSelectableYear(year: Int): Boolean = year >= LocalDate.now().year
}

@Composable
private fun ScheduledStudyRow(study: ScheduledStudy, onCancel: () -> Unit) {
    DayItem(
        title = study.subject,
        detail = pluralStringResource(
            R.plurals.scheduled_study_settings,
            study.sessionCount,
            study.sessionCount,
            study.studyMinutes,
            study.breakMinutes
        ),
        marker = scheduledMarker(),
        actionIcon = Icons.Outlined.Delete,
        actionDescription = stringResource(R.string.cancel_scheduled_study_accessibility, study.subject),
        actionColor = MaterialTheme.colorScheme.error,
        onAction = onCancel
    )
}
