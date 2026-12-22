package com.example.myapplication

import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardChoiceBuilder
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.areValidWrongOptions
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
    fun cardsWithoutValidOwnOptionsHaveNoChoices() {
        assertNull(FlashcardChoiceBuilder.build(Flashcard("O que é DNA?", "Material genético"), seed = 1))
        assertNull(
            FlashcardChoiceBuilder.build(
                this.card.copy(wrongOptions = listOf("Ribossomo", "ribossomo ", "Golgi")), seed = 1
            )
        )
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
