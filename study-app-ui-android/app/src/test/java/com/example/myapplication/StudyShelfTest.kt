package com.example.myapplication

import com.example.myapplication.feature.study.domain.FlashcardReviewPlanner
import com.example.myapplication.feature.study.domain.ShelfPeriod
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudyShelfTest {
    private val today = LocalDate.of(2026, 12, 19)

    @Test
    fun groupsTheSameSubjectAndKeepsTheOldestFirst() {
        val studies = listOf(
            this.study(" redes ", daysAgo = 0, minutes = 25),
            this.study("Inglês", daysAgo = 3, minutes = 10),
            this.study("Redes", daysAgo = 9, minutes = 50)
        )
        val review = ReviewSchedule("REDES", this.today, 1)

        val books = StudyShelf.subjects(studies, listOf(review))

        assertEquals(listOf("redes" to 75, "inglês" to 10), books.map { it.key to it.studyMinutes })
        assertEquals(review, books.first().review)
        assertNull(books.last().review)
    }

    @Test
    fun weekIncludesTodayAndCountsOnlyItsOwnMinutes() {
        val studies = listOf(
            this.study("Redes", daysAgo = 0, minutes = 5),
            this.study("Redes", daysAgo = 6, minutes = 10),
            this.study("Redes", daysAgo = 7, minutes = 100),
            this.study("Física", daysAgo = 7, minutes = 30)
        )

        val week = this.bookcases(studies, ShelfPeriod.WEEK).single().single()
        val month = this.bookcases(studies, ShelfPeriod.MONTH).single()

        assertEquals(this.today.minusDays(6) to this.today, week.start to week.end)
        assertEquals(listOf("redes" to 15), week.books.map { it.key to it.studyMinutes })
        assertEquals(1, week.books.single().position)
        assertEquals(listOf(0, 0, 2, 1), month.map { it.books.size })
        assertEquals(week, month.last())
        assertEquals(this.today.minusDays(27), month.first().start)
    }

    @Test
    fun monthsKeepTheirPlaceWhenTheyAreEmpty() {
        val studies = listOf(
            this.study("Redes", daysAgo = 0, minutes = 5),
            this.study("Redes", daysAgo = 40, minutes = 10)
        )

        val months = this.bookcases(studies, ShelfPeriod.THREE_MONTHS).single()

        assertEquals(listOf(10, 11, 12), months.map { it.start.monthValue })
        assertEquals(LocalDate.of(2026, 11, 30), months[1].end)
        assertEquals(listOf(emptyList(), listOf(10), listOf(5)), months.map { month ->
            month.books.map { it.studyMinutes }
        })
        assertEquals(6, this.bookcases(studies, ShelfPeriod.SIX_MONTHS).single().size)
        assertEquals(LocalDate.of(2026, 1, 1), this.bookcases(studies, ShelfPeriod.YEAR).single().first().start)
    }

    @Test
    fun eachYearWithStudiesHasItsOwnBookcase() {
        val studies = listOf(
            StudyEntry(LocalDate.of(2024, 2, 29), "Redes", "", 10),
            StudyEntry(LocalDate.of(2026, 3, 1), "Redes", "", 10)
        )

        val bookcases = this.bookcases(studies, ShelfPeriod.ALL)

        assertEquals(listOf(2026, 2024), bookcases.map { it.first().start.year })
        assertEquals(listOf(12, 12), bookcases.map { it.size })
        assertEquals(listOf(2), bookcases.last().filter { it.books.isNotEmpty() }.map { it.start.monthValue })
        assertEquals(listOf(2026), this.bookcases(emptyList(), ShelfPeriod.ALL).map { it.first().start.year })
    }

    @Test
    fun weeksOfAMonthCoverAllItsDays() {
        val studies = listOf(
            StudyEntry(LocalDate.of(2026, 10, 7), "Redes", "", 10),
            StudyEntry(LocalDate.of(2026, 10, 8), "Física", "", 20),
            StudyEntry(LocalDate.of(2026, 10, 31), "Redes", "", 30),
            StudyEntry(LocalDate.of(2026, 11, 1), "Redes", "", 40)
        )

        val weeks = StudyShelf.weeksOf(YearMonth.of(2026, 10), studies, emptyList())

        assertEquals(
            listOf(1 to 7, 8 to 14, 15 to 21, 22 to 31), weeks.map { it.start.dayOfMonth to it.end.dayOfMonth }
        )
        assertEquals(listOf(listOf(10), listOf(20), emptyList(), listOf(30)), weeks.map { week ->
            week.books.map { it.studyMinutes }
        })
    }

    @Test
    fun pendingReviewGoesOnlyOnTheNewestBookOfTheSubject() {
        val studies = listOf(
            this.study("Redes", daysAgo = 20, minutes = 5),
            this.study("Redes", daysAgo = 9, minutes = 5),
            this.study("Física", daysAgo = 1, minutes = 5)
        )
        val reviews = listOf(
            ReviewSchedule("Redes", this.today, 1), ReviewSchedule("Física", this.today.plusDays(1), 0)
        )
        val blocks = StudyShelf.bookcases(studies, reviews, ShelfPeriod.MONTH, this.today).single()

        assertEquals(mapOf("redes" to blocks[2]), StudyShelf.pendingReviews(blocks, this.today))
    }

    @Test
    fun stageFollowsTheReviewCycle() {
        assertEquals(0, StudyShelf.stage(null))
        assertEquals(listOf(1, 2, 3, 4, 4), listOf(0, 1, 2, 3, 9).map {
            StudyShelf.stage(ReviewSchedule("Redes", this.today, it))
        })
    }

    @Test
    fun startsANewShelfWhenTheBookDoesNotFit() {
        assertEquals(emptyList<IntRange>(), StudyShelf.rows(emptyList(), available = 100f, gap = 2f))
        assertEquals(listOf(0..1, 2..2), StudyShelf.rows(listOf(49f, 49f, 40f), available = 100f, gap = 2f))
        assertEquals(listOf(0..0, 1..1), StudyShelf.rows(listOf(50f, 49f), available = 100f, gap = 2f))
        assertEquals(listOf(0..0, 1..1), StudyShelf.rows(listOf(120f, 40f), available = 100f, gap = 2f))
    }

    @Test
    fun reviewTimeIsRoundedAndLimited() {
        assertEquals(listOf(1, 1, 2, 1_440), listOf(0L, 89_999L, 90_000L, Long.MAX_VALUE / 2)
            .map(FlashcardReviewPlanner::studyMinutes))
    }

    private fun bookcases(studies: List<StudyEntry>, period: ShelfPeriod) =
        StudyShelf.bookcases(studies, emptyList(), period, this.today)

    private fun study(subject: String, daysAgo: Long, minutes: Int) =
        StudyEntry(this.today.minusDays(daysAgo), subject, "", minutes)
}
