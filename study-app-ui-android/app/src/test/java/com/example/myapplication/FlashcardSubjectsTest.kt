package com.example.myapplication

import com.example.myapplication.feature.study.domain.FlashcardSubjectSummary
import com.example.myapplication.feature.study.domain.FlashcardSubjects
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FlashcardSubjectsTest {
    @Test
    fun groupsCardsStudiesAndPagesOfTheSameSubjectTypedInDifferentWays() {
        val cards = listOf(
            StoredFlashcard(" Física ", "P1", "R1"),
            StoredFlashcard("física", "P2", "R2"),
            StoredFlashcard("Biologia", "P3", "R3")
        )
        val studies = listOf(
            StudyEntry(LocalDate.of(2026, 12, 1), "QUÍMICA", "", 25),
            StudyEntry(LocalDate.of(2026, 12, 20), "Química", "Ligações.", 25),
            StudyEntry(LocalDate.of(2026, 12, 21), "FÍSICA", "Forças.", 25),
            StudyEntry(LocalDate.of(2026, 12, 22), "   ", "", 25)
        )
        val pages = listOf(
            SubjectNotionSource("1", "física", "conexao", "pagina-1", "Leis"),
            SubjectNotionSource("2", "Física", "outra", "pagina-2", "Energia"),
            SubjectNotionSource("3", "História", "conexao", "pagina-3", "Revoluções")
        )

        val summaries = FlashcardSubjects.summarize(cards, studies, pages) { key -> if (key == "física") 4 else 0 }

        assertEquals(
            listOf(
                FlashcardSubjectSummary("Biologia", 1, 0, 0),
                // The cards name the subject even when a newer study typed it in capitals.
                FlashcardSubjectSummary("Física", 2, 4, 2),
                FlashcardSubjectSummary("História", 0, 0, 1),
                // Without cards, the most recent study names the subject.
                FlashcardSubjectSummary("Química", 0, 0, 0)
            ),
            summaries
        )
    }
}
