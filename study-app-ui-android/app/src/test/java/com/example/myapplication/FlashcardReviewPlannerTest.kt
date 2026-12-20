package com.example.myapplication

import com.example.myapplication.feature.study.domain.FlashcardRating
import com.example.myapplication.feature.study.domain.FlashcardReviewPlanner
import com.example.myapplication.feature.study.domain.FlashcardReviewSettings
import com.example.myapplication.feature.study.domain.FlashcardReviewState
import com.example.myapplication.feature.study.domain.FlashcardSimilarity
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty.AGAIN
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty.EASY
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty.HARD
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardReviewPlannerTest {
    private val cards = (0 until 20).map { StoredFlashcard("Física", "P$it", "R", "c$it") }

    @Test
    fun repeatsDifficultCardsInAtMostHalfOfTheReview() {
        val ratings = (0 until 8).associate { "c$it" to FlashcardRating(if (it < 2) HARD else AGAIN, it.toLong()) } +
            mapOf("c8" to FlashcardRating(EASY, 1))
        val selected = FlashcardReviewPlanner.select(
            FlashcardReviewState(this.cards, ratings, FlashcardReviewSettings())
        )

        assertEquals(listOf("c2", "c3", "c4", "c5", "c6", "c9", "c10", "c11", "c12", "c13"), selected.map { it.id })
    }

    @Test
    fun easyCardsOnlyCompleteAReviewThatWouldBeShort() {
        val state = FlashcardReviewState(
            this.cards.take(4),
            mapOf("c0" to FlashcardRating(EASY, 9), "c1" to FlashcardRating(EASY, 3), "c2" to FlashcardRating(HARD, 5)),
            FlashcardReviewSettings()
        )
        val selected = FlashcardReviewPlanner.select(state)

        assertEquals(listOf("c2", "c3"), selected.map { it.id })
        assertEquals(listOf("c2", "c3", "c1", "c0"), FlashcardReviewPlanner.fill(state, selected).map { it.id })
    }

    @Test
    fun separatesRelatedQuestionsAndDiscardsOnlyTheSameOne() {
        val models = "Qual é a principal diferença entre os modelos ACID e BASE e em qual cenário cada um deve ser priorizado?"
        val guarantees = "Qual é a principal diferença entre as garantias de consistência ACID e BASE?"
        val sharding = "O que é sharding em bancos de dados?"
        val related = listOf(models, guarantees, sharding).map { StoredFlashcard("Banco", it, "R", it) }

        assertEquals(listOf(models, sharding, guarantees),
            FlashcardReviewPlanner.separateRelated(emptyList(), related).map { it.question })
        assertEquals(listOf(models, guarantees, sharding),
            FlashcardReviewPlanner.separateRelated(related.take(2), related.drop(2)).map { it.question })

        assertFalse(FlashcardSimilarity.isSameQuestion(models, guarantees))
        assertTrue(FlashcardSimilarity.isSameQuestion(guarantees,
            "Qual a diferença principal entre garantias de consistencia BASE e ACID"))
        assertFalse(FlashcardSimilarity.isSameQuestion(
            "Qual a diferença entre INNER JOIN e LEFT JOIN?", "Qual a diferença entre INNER JOIN e RIGHT JOIN?"))
    }

    @Test
    fun adjustsCountAndOutcomeToTheAnswers() {
        val mostlyEasy = List(8) { EASY } + List(2) { HARD }
        val balanced = List(6) { EASY } + List(4) { HARD }
        val mostlyHard = List(5) { EASY } + List(5) { HARD }
        val forgotten = List(6) { EASY } + List(4) { AGAIN }

        assertEquals(listOf(EASY, EASY, HARD, AGAIN),
            listOf(mostlyEasy, balanced, mostlyHard, forgotten).map(FlashcardReviewPlanner::outcome))
        assertEquals(listOf(8, 10, 12, 12), listOf(mostlyEasy, balanced, mostlyHard, forgotten)
            .map { FlashcardReviewPlanner.nextCardCount(10, it) })
        assertEquals(5, FlashcardReviewPlanner.nextCardCount(6, mostlyEasy))
        assertEquals(20, FlashcardReviewPlanner.nextCardCount(19, forgotten))
    }
}
