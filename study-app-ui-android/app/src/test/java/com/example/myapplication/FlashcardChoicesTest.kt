package com.example.myapplication

import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardChoiceBuilder
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.areValidWrongOptions
import com.example.myapplication.feature.study.domain.model.isValidShortAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardChoicesTest {
    private val card = Flashcard("Qual organela produz ATP?", " Mitocôndria ", listOf("Ribossomo", "Lisossomo", "Golgi"))

    @Test
    fun usesTheCardsOwnWrongOptionsInAStableShuffledOrder() {
        val choices = checkNotNull(FlashcardChoiceBuilder.build(this.card, seed = 7))

        assertEquals(setOf("Mitocôndria", "Ribossomo", "Lisossomo", "Golgi"), choices.options.toSet())
        assertEquals("Mitocôndria", choices.options[choices.correctIndex])
        assertEquals(choices, FlashcardChoiceBuilder.build(this.card, seed = 7))

        // Across reviews the right choice does not stay in the same place.
        val positions = (0 until 40).map { FlashcardChoiceBuilder.build(this.card, it)!!.correctIndex }
        assertTrue(positions.toSet().size > 1)
    }

    @Test
    fun eachExplanationFollowsItsOptionWhenTheyAreShuffled() {
        val reasons = mapOf(
            "Mitocôndria" to "Faz a respiração celular.", "Ribossomo" to "Monta proteínas.",
            "Lisossomo" to "Digere restos.", "Golgi" to "Empacota proteínas."
        )
        val explained = this.card.copy(explanations = reasons.values.toList())

        for (seed in 0 until 20) {
            val choices = checkNotNull(FlashcardChoiceBuilder.build(explained, seed))
            assertEquals(choices.options.map { reasons[it] }, choices.explanations)
        }

        // Incomplete explanations are not shown, and the question still works.
        val incomplete = checkNotNull(FlashcardChoiceBuilder.build(explained.copy(explanations = listOf("Só uma")), seed = 1))
        assertTrue(incomplete.explanations.isEmpty())
        assertEquals(4, incomplete.options.size)
    }

    @Test
    fun cardsWithoutValidOwnOptionsHaveNoChoices() {
        assertNull(FlashcardChoiceBuilder.build(Flashcard("O que é DNA?", "Material genético"), seed = 1))
        assertNull(
            FlashcardChoiceBuilder.build(
                this.card.copy(wrongOptions = listOf("Ribossomo", "ribossomo ", "Golgi")), seed = 1
            )
        )
    }

    @Test
    fun aLongAnswerIsChosenThroughItsShortVersion() {
        val long = Flashcard(
            "ACID ou BASE?", "x".repeat(301), listOf("Só BASE", "Só ACID", "Nenhum dos dois"),
            shortAnswer = " ACID para transações; BASE para escala "
        )
        val choices = checkNotNull(FlashcardChoiceBuilder.build(long, seed = 3))

        assertEquals("ACID para transações; BASE para escala", choices.options[choices.correctIndex])
        assertFalse(choices.options.contains(long.answer))
        assertNull(FlashcardChoiceBuilder.build(long.copy(shortAnswer = null), seed = 3))
        assertNull(FlashcardChoiceBuilder.build(long.copy(shortAnswer = "y".repeat(301)), seed = 3))
        assertNull(FlashcardChoiceBuilder.build(long.copy(shortAnswer = " só acid "), seed = 3))

        // A short answer is shown as it is, even if a short version was kept.
        val short = Flashcard("Unidade de força?", "Newton", listOf("Pascal", "Joule", "Watt"), shortAnswer = "N")
        assertEquals("Newton", FlashcardChoiceBuilder.build(short, seed = 1)!!.let { it.options[it.correctIndex] })
    }

    @Test
    fun acceptsAShortAnswerOnlyWhenItIsARealChoice() {
        assertTrue(isValidShortAnswer(null))
        assertTrue(isValidShortAnswer("Resumo"))
        assertFalse(isValidShortAnswer(" "))
        assertFalse(isValidShortAnswer("x".repeat(301)))
        assertFalse(areValidWrongOptions("Longa", listOf("Resumo", "b", "c"), shortAnswer = " resumo "))
        assertFalse(StoredFlashcard("Banco", "Q", "Longa", shortAnswer = " ").isValid())
        assertTrue(StoredFlashcard("Banco", "Q", "Longa", wrongOptions = listOf("a", "b", "c"), shortAnswer = "R").isValid())
    }

    @Test
    fun acceptsNoneOrThreeDifferentWrongOptions() {
        assertTrue(areValidWrongOptions("Newton", emptyList()))
        assertTrue(areValidWrongOptions("Newton", listOf("Pascal", "Joule", "Watt")))
        assertFalse(areValidWrongOptions("Newton", listOf("Pascal", "Joule")))
        assertFalse(areValidWrongOptions("Newton", listOf("Pascal", "Joule", "Watt", "Volt")))
        assertFalse(areValidWrongOptions("Newton", listOf("Pascal", "Joule", " newton")))
        assertFalse(areValidWrongOptions("Newton", listOf("Pascal", "PASCAL", "Watt")))
        assertFalse(areValidWrongOptions("Newton", listOf("Pascal", " ", "Watt")))
        assertFalse(areValidWrongOptions("Newton", listOf("Pascal", "x".repeat(301), "Watt")))
        assertFalse(StoredFlashcard("Física", "Unidade de força?", "Newton", wrongOptions = listOf("a", "b")).isValid())
        assertTrue(StoredFlashcard("Física", "Unidade de força?", "Newton", wrongOptions = listOf("a", "b", "c")).isValid())
    }
}
