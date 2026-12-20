package com.example.myapplication

import com.example.myapplication.feature.study.domain.FlashcardReviewPlanner
import com.example.myapplication.feature.study.domain.ShelfPeriod
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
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

        val books = StudyShelf.books(studies, listOf(review), period = null, this.today)

        assertEquals(listOf("redes" to 75, "inglês" to 10), books.map { it.key to it.studyMinutes })
        assertEquals(review, books.first().review)
        assertNull(books.last().review)
    }

    @Test
    fun periodIncludesTodayAndCountsOnlyItsOwnMinutes() {
        val studies = listOf(
            this.study("Redes", daysAgo = 0, minutes = 5),
            this.study("Redes", daysAgo = 6, minutes = 10),
            this.study("Redes", daysAgo = 7, minutes = 100),
            this.study("Física", daysAgo = 7, minutes = 30)
        )

        val week = StudyShelf.books(studies, emptyList(), ShelfPeriod.WEEK, this.today)
        val month = StudyShelf.books(studies, emptyList(), ShelfPeriod.MONTH, this.today)

        assertEquals(listOf("redes" to 15), week.map { it.key to it.studyMinutes })
        assertEquals(1, week.single().position)
        assertEquals(setOf("redes" to 115, "física" to 30), month.map { it.key to it.studyMinutes }.toSet())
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
        assertEquals(emptyList<IntRange>(), StudyShelf.rows(emptyList(), available = 100, gap = 2))
        assertEquals(listOf(0..1, 2..2), StudyShelf.rows(listOf(49, 49, 40), available = 100, gap = 2))
        assertEquals(listOf(0..0, 1..1), StudyShelf.rows(listOf(50, 49), available = 100, gap = 2))
        assertEquals(listOf(0..0, 1..1), StudyShelf.rows(listOf(120, 40), available = 100, gap = 2))
    }

    @Test
    fun reviewTimeIsRoundedAndLimited() {
        assertEquals(listOf(1, 1, 2, 1_440), listOf(0L, 89_999L, 90_000L, Long.MAX_VALUE / 2)
            .map(FlashcardReviewPlanner::studyMinutes))
    }

    private fun study(subject: String, daysAgo: Long, minutes: Int) =
        StudyEntry(this.today.minusDays(daysAgo), subject, "", minutes)
}
