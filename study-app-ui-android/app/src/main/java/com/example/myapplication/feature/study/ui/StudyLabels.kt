package com.example.myapplication.feature.study.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.SpacedRepetitionSchedule
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.ui.components.dateFormatter
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Review stages of a subject: one per interval of [SpacedRepetitionSchedule]. */
const val BOOK_STAGES = 4

/** Whether a subject's review is due today, overdue or neither. */
enum class BookMarker { NONE, DUE, OVERDUE }

private const val MINUTES_PER_HOUR = 60
private const val MONTHS_WITHOUT_YEAR = 10L

internal fun reviewMarker(review: ReviewSchedule?, today: LocalDate): BookMarker = when {
    review == null || review.dueDate.isAfter(today) -> BookMarker.NONE
    review.dueDate.isBefore(today) -> BookMarker.OVERDUE
    else -> BookMarker.DUE
}

@Composable
internal fun reviewStatusLabel(review: ReviewSchedule?, today: LocalDate): String = when {
    review == null -> stringResource(R.string.review_status_none)
    review.dueDate.isAfter(today) -> stringResource(R.string.review_status_later, futureDateLabel(review.dueDate, today))
    review.dueDate.isBefore(today) -> {
        val days = ChronoUnit.DAYS.between(review.dueDate, today).toInt()
        pluralStringResource(R.plurals.review_status_overdue, days, days)
    }
    else -> {
        val days = SpacedRepetitionSchedule.intervalsInDays[StudyShelf.stage(review) - 1].toInt()
        pluralStringResource(R.plurals.review_status_today, days, days)
    }
}

@Composable
internal fun futureDateLabel(date: LocalDate, today: LocalDate): String =
    if (date == today.plusDays(1)) {
        stringResource(R.string.date_tomorrow)
    } else {
        val pattern = if (date.isBefore(today.plusMonths(MONTHS_WITHOUT_YEAR))) {
            R.string.date_format_long_without_year
        } else {
            R.string.date_format_long
        }

        stringResource(R.string.date_on, date.format(dateFormatter(pattern)))
    }

@Composable
internal fun studyTimeLabel(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val remaining = minutes % MINUTES_PER_HOUR

    return when {
        hours == 0 -> stringResource(R.string.study_time_minutes, remaining)
        remaining == 0 -> stringResource(R.string.study_time_hours, hours)
        else -> stringResource(R.string.study_time_hours_minutes, hours, remaining)
    }
}
