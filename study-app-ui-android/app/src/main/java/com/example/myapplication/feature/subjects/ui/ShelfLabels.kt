package com.example.myapplication.feature.subjects.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.ShelfBlock
import com.example.myapplication.feature.study.domain.ShelfBook
import com.example.myapplication.feature.study.domain.ShelfPeriod
import com.example.myapplication.feature.study.domain.SpacedRepetitionSchedule
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.ui.reviewMarker
import com.example.myapplication.feature.study.ui.reviewStatusLabel
import com.example.myapplication.feature.study.ui.studyTimeLabel
import com.example.myapplication.feature.study.ui.BOOK_STAGES
import com.example.myapplication.feature.study.ui.BookMarker
import com.example.myapplication.ui.components.appLocale
import com.example.myapplication.ui.components.dateFormatter
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun fullMonthLabel(month: YearMonth): String =
    capitalize(month.atDay(1).format(dateFormatter(R.string.date_format_month_and_year)))

/** "Dez" for a month and "7–13 dez" for a week. */
@Composable
internal fun blockName(block: ShelfBlock): String {
    val month = monthAbbreviation(block.end)

    return when {
        isWholeMonth(block) -> capitalize(month)
        block.start.month == block.end.month -> stringResource(
            R.string.shelf_days_in_month, block.start.dayOfMonth, block.end.dayOfMonth, month
        )
        else -> stringResource(
            R.string.shelf_days_across_months,
            block.start.dayOfMonth, monthAbbreviation(block.start), block.end.dayOfMonth, month
        )
    }
}

@Composable
internal fun blockLabel(block: ShelfBlock): String {
    val name = blockName(block)

    return if (block.books.isEmpty()) name else stringResource(R.string.shelf_block_label, name, block.books.size)
}

/** What a screen reader says for a block. A month has no books to visit, so it also tells their names. */
@Composable
internal fun blockDescription(block: ShelfBlock): String {
    val count = block.books.size
    val name = if (isWholeMonth(block)) fullMonthLabel(YearMonth.from(block.start)) else blockName(block)

    if (count == 0) return stringResource(R.string.shelf_block_empty, name)

    val description = pluralStringResource(R.plurals.shelf_block_count, count, name, count)

    return if (isWholeMonth(block)) {
        stringResource(R.string.shelf_block_subjects, description, block.books.joinToString { it.subject })
    } else {
        description
    }
}

@Composable
internal fun bookcaseTitle(period: ShelfPeriod, blocks: List<ShelfBlock>): String = when (period) {
    ShelfPeriod.ALL -> blocks.first().start.year.toString()
    ShelfPeriod.WEEK -> stringResource(R.string.shelf_last_week)
    ShelfPeriod.MONTH -> stringResource(R.string.shelf_last_four_weeks)
    else -> {
        val first = blocks.first().start
        val last = blocks.last().start
        val monthAndYear = dateFormatter(R.string.date_format_month_and_year)
        val monthName = dateFormatter(R.string.date_format_month)
        val start = first.format(if (first.year == last.year) monthName else monthAndYear)
        stringResource(R.string.shelf_month_range, capitalize(start), last.format(monthAndYear))
    }
}

@Composable
internal fun bookSummary(book: ShelfBook, today: LocalDate): String = stringResource(
    R.string.shelf_book_summary, studyTimeLabel(book.studyMinutes), reviewStatusLabel(book.review, today)
)

/** The summary of a chosen book, with the dates of its block and the stage of its review. */
@Composable
internal fun selectedSummary(book: ShelfBook, block: ShelfBlock, today: LocalDate): String = stringResource(
    R.string.shelf_selected_summary, studyTimeLabel(book.studyMinutes), blockName(block), reviewWithStage(book, today)
)

@Composable
private fun reviewWithStage(book: ShelfBook, today: LocalDate): String {
    val status = reviewStatusLabel(book.review, today)
    val stage = StudyShelf.stage(book.review)

    if (stage == 0) return status

    // The status of a review due today already tells its interval.
    if (reviewMarker(book.review, today) == BookMarker.DUE) {
        return stringResource(R.string.shelf_review_stage, status, stage, BOOK_STAGES)
    }

    val days = SpacedRepetitionSchedule.intervalsInDays[stage - 1].toInt()

    return pluralStringResource(R.plurals.shelf_review_stage_days, days, status, days, stage, BOOK_STAGES)
}

private fun isWholeMonth(block: ShelfBlock): Boolean =
    block.start.dayOfMonth == 1 && block.end == YearMonth.from(block.start).atEndOfMonth()

@Composable
private fun monthAbbreviation(date: LocalDate): String =
    date.format(dateFormatter(R.string.date_format_month_abbreviation)).removeSuffix(".")

@Composable
private fun capitalize(text: String): String {
    val locale = appLocale()

    return text.replaceFirstChar { it.titlecase(locale) }
}
