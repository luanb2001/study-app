package com.example.myapplication

import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardStudyMetadata
import com.example.myapplication.feature.study.domain.StudyNotesFlashcards
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyNotesFlashcardsTest {
    private val first = LocalDate.of(2026, 12, 1)
    private val last = LocalDate.of(2026, 12, 7)

    private fun request(vararg studies: FlashcardStudyMetadata) =
        FlashcardGenerationRequest(subject = "Database", studySummaries = emptyList(), studies = studies.toList())

    @Test
    fun definitionsInTheNotesBecomeQuestions() {
        val cards = StudyNotesFlashcards.build(
            this.request(
                FlashcardStudyMetadata(this.first, "Índice é uma estrutura que acelera buscas. NoSQL: bancos sem esquema fixo.", 50, 2)
            )
        )

        assertTrue(cards.any { it.question == "O que é Índice?" && it.answer == "Uma estrutura que acelera buscas" })
        assertTrue(cards.any { it.question == "O que é NoSQL?" && it.answer == "Bancos sem esquema fixo" })
    }

    @Test
    fun theProgressCardUsesEveryStudyIncludingThoseWithoutNotes() {
        val cards = StudyNotesFlashcards.build(
            this.request(
                FlashcardStudyMetadata(this.last, "Transações garantem atomicidade entre várias operações do banco.", 25, 1),
                FlashcardStudyMetadata(this.first, "", 75, 3)
            )
        )
        val progress = cards.single { it.question == "Quanto você já se dedicou a Database?" }

        assertEquals("2 estudos, 4 sessões e 1 h 40 min, de 01/12/2026 a 07/12/2026.", progress.answer)
        assertTrue(cards.any { it.question == "O que você estudou de Database em 07/12/2026?" })
        assertTrue(cards.none { it.question.contains("01/12/2026") })
    }

    @Test
    fun longSentencesBecomeGapsWithTheirMostSpecificWordHidden() {
        val cards = StudyNotesFlashcards.build(
            this.request(FlashcardStudyMetadata(this.first, "Usei normalização para remover dados duplicados das tabelas", 30, 1))
        )
        val gap = cards.single { it.question.startsWith("Complete:") }

        assertEquals("Complete: Usei _____ para remover dados duplicados das tabelas", gap.question)
        assertTrue(gap.answer.startsWith("normalização"))
    }

    @Test
    fun withoutNotesThereAreStillThreeCardsAboutTheSubject() {
        val cards = StudyNotesFlashcards.build(this.request())

        assertEquals(3, cards.size)
        assertTrue(cards.all { it.question.contains("Database") })
    }

    @Test
    fun theCardCountIsRespected() {
        val notes = (1..30).joinToString(". ") { "Conceito$it é a definição número $it" }
        val cards = StudyNotesFlashcards.build(
            this.request(FlashcardStudyMetadata(this.first, notes, 30, 1)).copy(cardCount = 5)
        )

        assertEquals(5, cards.size)
    }
}
