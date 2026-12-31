package com.example.myapplication.feature.calendar.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.ui.components.appLocale
import com.example.myapplication.ui.components.dateFormatter
import com.example.myapplication.ui.design.CalendarDay
import com.example.myapplication.ui.design.CalendarDayState
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing
import com.example.myapplication.ui.theme.tabularNumbers
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun DayItem(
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
internal fun CalendarMonthCard(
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
    val locale = appLocale()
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
                    text = month.format(dateFormatter(R.string.date_format_calendar_title))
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
        description = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(appLocale())),
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
internal fun CalendarLegend() {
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
