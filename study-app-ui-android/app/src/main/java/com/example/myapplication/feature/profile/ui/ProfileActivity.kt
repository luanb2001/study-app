package com.example.myapplication.feature.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.R
import com.example.myapplication.ui.components.EmptyState
import com.example.myapplication.ui.components.StatTile
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.SurfaceTone
import com.example.myapplication.ui.components.dateFormatter
import com.example.myapplication.ui.design.ActivityGrid
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.theme.StudyExtraColors
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing
import com.example.myapplication.ui.theme.studyColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Year
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

@Composable
internal fun StreakCard(streakDays: Int) {
    SurfaceCard(tone = SurfaceTone.TONAL) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(
                    text = stringResource(R.string.profile_study_streak),
                    style = StudyTextStyles.label,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = streakDays.toString(),
                    style = StudyTextStyles.timer.copy(fontSize = 40.sp, lineHeight = 44.sp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.streak_days),
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Icon(
                Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}

@Composable
internal fun ActivityHeatmapCard(
    year: Int,
    today: LocalDate,
    sessionCounts: Map<LocalDate, Int>,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit
) {
    val calendarYear = Year.of(year)
    val firstDay = calendarYear.atDay(1)
    val lastDay = calendarYear.atDay(calendarYear.length())
    val firstWeek = firstDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val lastWeek = lastDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekCount = (ChronoUnit.DAYS.between(firstWeek, lastWeek) / 7 + 1).toInt()
    val weeks = List(weekCount) { week ->
        List(7) { day ->
            val date = firstWeek.plusDays(week * 7L + day)

            if (date.year == year) activityLevel(sessionCounts[date] ?: 0) else null
        }
    }
    val total = sessionCounts.values.sum()

    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.profile_activity_title),
                    modifier = Modifier.semantics { heading() },
                    style = StudyTextStyles.cardTitle
                )
                Text(
                    text = stringResource(R.string.profile_contributions_in_year_label, year),
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RoundIconButton(
                icon = Icons.Outlined.ChevronLeft,
                contentDescription = stringResource(R.string.profile_previous_year),
                onClick = onPreviousYear,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
            Spacer(Modifier.width(8.dp))
            RoundIconButton(
                icon = Icons.Outlined.ChevronRight,
                contentDescription = stringResource(R.string.profile_next_year),
                onClick = onNextYear,
                enabled = year < today.year,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        }
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
        Text(
            text = stringResource(R.string.profile_activity_description),
            style = StudyTextStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        if (sessionCounts.isEmpty()) {
            EmptyState(R.string.profile_activity_empty, year)
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // A whole year fits the card: 5 dp squares at least, larger when there is room.
                val cell = ((maxWidth - ACTIVITY_GAP * (weekCount - 1)) / weekCount).coerceIn(5.dp, 10.dp)

                Column {
                    MonthLabels(calendarYear, firstWeek, cell + ACTIVITY_GAP)
                    ActivityGrid(
                        weeks = weeks,
                        description = stringResource(R.string.profile_contributions_in_year, total, year),
                        cell = cell,
                        gap = ACTIVITY_GAP
                    )
                }
            }

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.profile_less),
                    style = StudyTextStyles.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(4.dp))

                for (level in 0 until StudyExtraColors.ActivityLevels) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(MaterialTheme.studyColors.activityLevel(level), RoundedCornerShape(2.dp))
                    )
                }

                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.profile_more),
                    style = StudyTextStyles.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

    }
}

private val ACTIVITY_GAP = 1.dp

private fun activityLevel(sessions: Int): Int = when {
    sessions <= 0 -> 0
    sessions == 1 -> 1
    sessions == 2 -> 2
    sessions <= 4 -> 3
    else -> 4
}

@Composable
private fun MonthLabels(year: Year, firstWeek: LocalDate, columnStep: androidx.compose.ui.unit.Dp) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = StudyTextStyles.label
    val monthFormatter = dateFormatter(R.string.date_format_month_abbreviation)
    val labels = remember(year, firstWeek, columnStep, textMeasurer, style, density, monthFormatter) {
        var nextStart: androidx.compose.ui.unit.Dp? = null

        (12 downTo 1).mapNotNull { monthNumber ->
            val monthDate = year.atMonth(monthNumber).atDay(1)
            val text = monthDate.format(monthFormatter).removeSuffix(".")
            val x = columnStep * (ChronoUnit.DAYS.between(firstWeek, monthDate).toInt() / 7)
            val width = with(density) { textMeasurer.measure(text, style).size.width.toDp() }
            val limit = nextStart

            if (limit != null && x + width + MONTH_LABEL_GAP > limit) return@mapNotNull null

            nextStart = x
            text to x
        }
    }

    Box(Modifier.fillMaxWidth().height(18.dp).clearAndSetSemantics {}) {

        for ((text, x) in labels) {
            Text(
                text = text,
                modifier = Modifier.offset(x = x),
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

    }
}

private val MONTH_LABEL_GAP = 4.dp

@Composable
internal fun ProfileStatCard(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    SurfaceCard(modifier = modifier) {
        StatTile(value = value, label = label, icon = icon)
    }
}
