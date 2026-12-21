package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import java.time.LocalDate
import java.time.YearMonth

enum class ShelfPeriod { ALL, WEEK, MONTH, THREE_MONTHS, SIX_MONTHS, YEAR }

/** One subject on the shelf, with the time studied in the dates it stands for. */
data class ShelfBook(
    val key: String,
    val subject: String,
    /** Place among all subjects, also when some of them are not shown. It gives the book its colour. */
    val position: Int,
    val studyMinutes: Int,
    val review: ReviewSchedule?
)

/** A space of the bookcase: one month or one week, from [start] to [end], both included. */
data class ShelfBlock(val start: LocalDate, val end: LocalDate, val books: List<ShelfBook> = emptyList())

object StudyShelf {
    private const val DAYS_IN_WEEK = 7L
    private const val MONTHS_IN_YEAR = 12
    private val weekStartsInMonth = listOf(1, 8, 15, 22)

    /** Every subject with a study in any date. The oldest subject comes first. */
    fun subjects(studies: List<StudyEntry>, reviews: List<ReviewSchedule>): List<ShelfBook> =
        this.groupBySubject(studies, reviews).map { it.book(it.entries) }

    /**
     * The bookcases of [period], each one with a fixed number of blocks in date order.
     * [ShelfPeriod.ALL] has one bookcase for each year, newest first, and the others have only one.
     */
    fun bookcases(
        studies: List<StudyEntry>,
        reviews: List<ReviewSchedule>,
        period: ShelfPeriod,
        today: LocalDate
    ): List<List<ShelfBlock>> {
        val month = YearMonth.from(today)
        val bookcases = when (period) {
            ShelfPeriod.ALL -> (studies.map { it.date.year } + today.year).distinct().sortedDescending()
                .map { this.months(YearMonth.of(it, MONTHS_IN_YEAR), MONTHS_IN_YEAR) }
            ShelfPeriod.WEEK -> listOf(this.weeks(today, 1))
            ShelfPeriod.MONTH -> listOf(this.weeks(today, 4))
            ShelfPeriod.THREE_MONTHS -> listOf(this.months(month, 3))
            ShelfPeriod.SIX_MONTHS -> listOf(this.months(month, 6))
            ShelfPeriod.YEAR -> listOf(this.months(month, MONTHS_IN_YEAR))
        }
        val subjects = this.groupBySubject(studies, reviews)

        return bookcases.map { blocks -> blocks.map { this.fill(it, subjects) } }
    }

    /** Four blocks for one month. The last one also has the days after the 28th. */
    fun weeksOf(month: YearMonth, studies: List<StudyEntry>, reviews: List<ReviewSchedule>): List<ShelfBlock> {
        val subjects = this.groupBySubject(studies, reviews)

        return this.weekStartsInMonth.mapIndexed { index, day ->
            val end = this.weekStartsInMonth.getOrNull(index + 1)?.let { month.atDay(it - 1) } ?: month.atEndOfMonth()
            this.fill(ShelfBlock(month.atDay(day), end), subjects)
        }
    }

    /** The last block where each subject with a review due until [today] appears, by subject key. */
    fun pendingReviews(blocks: List<ShelfBlock>, today: LocalDate): Map<String, ShelfBlock> = blocks
        .flatMap { block -> block.books.map { it to block } }
        .filter { (book, _) -> book.review?.dueDate?.isAfter(today) == false }
        .associate { (book, block) -> book.key to block }

    /** Position in the 1, 7, 21 and 60 day cycle, from 1 to 4. Zero means there is no review. */
    fun stage(review: ReviewSchedule?): Int =
        review?.let { it.intervalIndex.coerceIn(0, SpacedRepetitionSchedule.intervalsInDays.lastIndex) + 1 } ?: 0

    /** Splits items of the given [widths] into shelves that fit [available], keeping their order. */
    fun rows(widths: List<Float>, available: Float, gap: Float): List<IntRange> {
        val rows = mutableListOf<IntRange>()
        var start = 0
        var used = 0f

        widths.forEachIndexed { index, width ->
            val needed = if (index == start) width else used + gap + width

            if (needed > available && index > start) {
                rows += start until index
                start = index
                used = width
            } else {
                used = needed
            }

        }

        if (start < widths.size) rows += start until widths.size

        return rows
    }

    private fun months(last: YearMonth, count: Int): List<ShelfBlock> = (count - 1 downTo 0)
        .map { last.minusMonths(it.toLong()) }
        .map { ShelfBlock(it.atDay(1), it.atEndOfMonth()) }

    private fun weeks(last: LocalDate, count: Int): List<ShelfBlock> = (count - 1 downTo 0)
        .map { last.minusWeeks(it.toLong()) }
        .map { ShelfBlock(it.minusDays(this.DAYS_IN_WEEK - 1), it) }

    /** The subjects studied first come first. */
    private fun fill(block: ShelfBlock, subjects: List<SubjectStudies>): ShelfBlock {
        val books = subjects
            .map { subject -> subject to subject.entries.filter { it.date in block.start..block.end } }
            .filter { (_, entries) -> entries.isNotEmpty() }
            .sortedBy { (_, entries) -> entries.minOf { it.date } }
            .map { (subject, entries) -> subject.book(entries) }

        return block.copy(books = books)
    }

    private fun groupBySubject(studies: List<StudyEntry>, reviews: List<ReviewSchedule>): List<SubjectStudies> {
        val reviewsBySubject = reviews.associateBy { studySubjectKey(it.subject) }

        return studies
            .groupBy { studySubjectKey(it.subject) }
            .entries
            .sortedWith(compareBy({ (_, entries) -> entries.minOf { it.date } }, { it.key }))
            .mapIndexed { position, (key, entries) ->
                SubjectStudies(key, entries.maxBy { it.date }.subject, position, entries, reviewsBySubject[key])
            }
    }
}

private class SubjectStudies(
    private val key: String,
    private val subject: String,
    private val position: Int,
    val entries: List<StudyEntry>,
    private val review: ReviewSchedule?
) {
    fun book(entries: List<StudyEntry>) =
        ShelfBook(this.key, this.subject, this.position, entries.sumOf { it.durationMinutes }, this.review)
}
