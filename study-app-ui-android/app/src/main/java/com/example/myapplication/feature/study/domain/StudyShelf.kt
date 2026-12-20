package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import java.time.LocalDate

/** Rolling periods counted back from today, including it. */
enum class ShelfPeriod(val days: Long) {
    WEEK(7),
    MONTH(30),
    THREE_MONTHS(90),
    SIX_MONTHS(180),
    YEAR(365)
}

/** One subject on the shelf, with the time studied in the chosen period. */
data class ShelfBook(
    val key: String,
    val subject: String,
    /** Place among all subjects, also when a period hides some of them. It gives the book its colour. */
    val position: Int,
    val studyMinutes: Int,
    val review: ReviewSchedule?
)

object StudyShelf {
    /** Subjects studied in [period], or in any date when it is null. The oldest subject comes first. */
    fun books(
        studies: List<StudyEntry>,
        reviews: List<ReviewSchedule>,
        period: ShelfPeriod?,
        today: LocalDate
    ): List<ShelfBook> {
        val reviewsBySubject = reviews.associateBy { studySubjectKey(it.subject) }

        return studies
            .groupBy { studySubjectKey(it.subject) }
            .entries
            .sortedWith(compareBy({ (_, entries) -> entries.minOf { it.date } }, { it.key }))
            .mapIndexedNotNull { position, (key, entries) ->
                val inPeriod = entries.filter { period == null || it.date.isAfter(today.minusDays(period.days)) }

                if (inPeriod.isEmpty()) return@mapIndexedNotNull null

                ShelfBook(
                    key = key,
                    subject = entries.maxBy { it.date }.subject,
                    position = position,
                    studyMinutes = inPeriod.sumOf { it.durationMinutes },
                    review = reviewsBySubject[key]
                )
            }
    }

    /** Position in the 1, 7, 21 and 60 day cycle, from 1 to 4. Zero means there is no review. */
    fun stage(review: ReviewSchedule?): Int =
        review?.let { it.intervalIndex.coerceIn(0, SpacedRepetitionSchedule.intervalsInDays.lastIndex) + 1 } ?: 0

    /** Splits items of the given [widths] into shelves that fit [available], keeping their order. */
    fun rows(widths: List<Int>, available: Int, gap: Int): List<IntRange> {
        val rows = mutableListOf<IntRange>()
        var start = 0
        var used = 0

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
}
