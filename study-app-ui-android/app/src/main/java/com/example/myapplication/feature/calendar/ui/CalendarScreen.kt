package com.example.myapplication.feature.calendar.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.design.CalendarDay
import com.example.myapplication.ui.design.CalendarDayState
import com.example.myapplication.ui.design.FloatingTextButton
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.tabularNumbers
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.ui.components.ConfirmActionDialog
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.rememberLocalSaveAction
import com.example.myapplication.ui.theme.spacing
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val calendarDayDescription = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
    .withLocale(Locale.forLanguageTag("pt-BR"))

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
    val locale = Locale.forLanguageTag("pt-BR")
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

/** Room below the content for the floating Agendar button. */
private val FAB_CLEARANCE = 72.dp

/** Marker colours: the legend chips name each one, so colour is never the only signal. */
@Composable
private fun studyMarker() = MaterialTheme.colorScheme.primary

@Composable
private fun reviewMarker() = MaterialTheme.colorScheme.onSurface

@Composable
private fun scheduledMarker() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)

@Composable
private fun CalendarSelectedDayCard(
    selectedDate: LocalDate,
    studies: List<StudyEntry>,
    scheduledStudies: List<ScheduledStudy>,
    reviews: List<ReviewSchedule>,
    onDeleteStudy: (StudyEntry) -> Unit,
    onCancelScheduledStudy: (ScheduledStudy) -> Unit,
    onRescheduleReview: suspend (String, LocalDate) -> Boolean
) {
    val locale = Locale.forLanguageTag("pt-BR")
    SurfaceCard {
        Column {
            Text(
                text = stringResource(
                    R.string.calendar_selected_day,
                    selectedDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", locale))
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

/** An item of the selected day: a tonal block with its marker, text and one icon action. */
@Composable
private fun DayItem(
    title: String,
    detail: String,
    marker: Color,
    actionIcon: ImageVector,
    actionDescription: String,
    actionColor: Color,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, DAY_ITEM_SHAPE)
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).background(marker, CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = StudyTextStyles.body, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = detail,
                style = StudyTextStyles.secondary.tabularNumbers,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        RoundIconButton(
            icon = actionIcon,
            contentDescription = actionDescription,
            onClick = onAction,
            containerColor = Color.Transparent,
            contentColor = actionColor
        )
    }
}

private val DAY_ITEM_SHAPE = RoundedCornerShape(18.dp)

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
private fun CalendarMonthCard(
    month: LocalDate,
    selectedDate: LocalDate,
    today: LocalDate,
    weekdays: List<String>,
    studyRecords: Map<LocalDate, List<StudyEntry>>,
    scheduledRecords: Map<LocalDate, List<ScheduledStudy>>,
    reviewRecords: Map<LocalDate, List<ReviewSchedule>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val locale = Locale.forLanguageTag("pt-BR")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)
            .padding(horizontal = 8.dp, vertical = 16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
                        .replaceFirstChar { it.titlecase(locale) },
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = StudyTextStyles.screenTitle.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                RoundIconButton(
                    icon = Icons.Outlined.ChevronLeft,
                    contentDescription = stringResource(R.string.calendar_previous_month),
                    onClick = onPreviousMonth,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Spacer(Modifier.width(8.dp))
                RoundIconButton(
                    icon = Icons.Outlined.ChevronRight,
                    contentDescription = stringResource(R.string.calendar_next_month),
                    onClick = onNextMonth,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

            Column(
                modifier = Modifier.pointerInput(month, selectedDate) {
                    var horizontalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { horizontalDrag = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            horizontalDrag += dragAmount
                        },
                        onDragEnd = {

                            when {
                                horizontalDrag > 80f -> onPreviousMonth()
                                horizontalDrag < -80f -> onNextMonth()
                            }

                        }
                    )
                }
            ) {
                AnimatedContent(
                    targetState = month,
                    transitionSpec = {
                        val movingForward = targetState.isAfter(initialState)
                        val enterOffset = if (movingForward) 1 else -1
                        val exitOffset = -enterOffset
                        val enter = slideInHorizontally(tween(300)) { enterOffset * it } +
                            fadeIn(tween(180))
                        val exit = slideOutHorizontally(tween(300)) { exitOffset * it } +
                            fadeOut(tween(180))
                        ContentTransform(enter, exit, sizeTransform = null)
                    },
                    label = "calendar_month_grid"
                ) { animatedMonth ->
                    CalendarMonthGrid(
                        month = animatedMonth,
                        selectedDate = selectedDate,
                        today = today,
                        weekdays = weekdays,
                        studyRecords = studyRecords,
                        scheduledRecords = scheduledRecords,
                        reviewRecords = reviewRecords,
                        onSelectDate = onSelectDate
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarMonthGrid(
    month: LocalDate,
    selectedDate: LocalDate,
    today: LocalDate,
    weekdays: List<String>,
    studyRecords: Map<LocalDate, List<StudyEntry>>,
    scheduledRecords: Map<LocalDate, List<ScheduledStudy>>,
    reviewRecords: Map<LocalDate, List<ReviewSchedule>>,
    onSelectDate: (LocalDate) -> Unit
) {
    val leadingDays = month.dayOfWeek.value - DayOfWeek.MONDAY.value
    val weekCount = (leadingDays + month.lengthOfMonth() + 6) / 7

    Column {
        Row(modifier = Modifier.fillMaxWidth()) {

            weekdays.forEach { weekday ->
                Text(
                    text = weekday,
                    modifier = Modifier.weight(1f),
                    style = StudyTextStyles.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

        repeat(weekCount) { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val dayNumber = week * 7 + weekday - leadingDays + 1

                    if (dayNumber in 1..month.lengthOfMonth()) {
                        val date = month.withDayOfMonth(dayNumber)
                        CalendarDay(
                            date = date,
                            studies = studyRecords[date].orEmpty(),
                            scheduledStudies = scheduledRecords[date].orEmpty(),
                            reviews = reviewRecords[date].orEmpty(),
                            isToday = date == today,
                            isSelected = date == selectedDate,
                            onClick = { onSelectDate(date) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f).height(48.dp))
                    }

                }
            }

            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun CalendarDay(
    date: LocalDate,
    studies: List<StudyEntry>,
    scheduledStudies: List<ScheduledStudy>,
    reviews: List<ReviewSchedule>,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val markers = buildList {
        if (studies.isNotEmpty()) add(studyMarker())
        if (reviews.isNotEmpty()) add(reviewMarker())
        if (scheduledStudies.isNotEmpty()) add(scheduledMarker())
    }

    CalendarDay(
        day = date.dayOfMonth.toString(),
        state = if (isToday) CalendarDayState.TODAY else CalendarDayState.NORMAL,
        selected = isSelected,
        markers = markers,
        description = date.format(calendarDayDescription),
        onClick = onClick,
        modifier = modifier
    )
}

/** The legend as chips: each marker colour with its name. */
@Composable
private fun CalendarLegend() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = MaterialTheme.spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            R.string.calendar_legend_study to studyMarker(),
            R.string.calendar_legend_review to reviewMarker(),
            R.string.calendar_legend_scheduled to scheduledMarker()
        ).forEach { (label, color) ->
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                    .heightIn(min = 32.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(6.dp).background(color, CircleShape))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(label),
                    style = StudyTextStyles.label,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ReviewScheduleRow(
    review: ReviewSchedule,
    onReschedule: suspend (LocalDate) -> Boolean
) {
    var showDatePicker by rememberSaveable(review.id) { mutableStateOf(false) }
    val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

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
