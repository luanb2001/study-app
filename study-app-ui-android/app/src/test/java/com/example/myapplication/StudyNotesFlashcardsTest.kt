package com.example.myapplication

import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardStudyMetadata
import com.example.myapplication.feature.study.domain.StudyNotesFlashcards
import com.example.myapplication.feature.study.domain.StudyNotesProgress
import com.example.myapplication.feature.study.domain.StudyNotesTexts
import java.time.LocalDate
import java.util.Locale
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
            ),
            FakeStudyNotesTexts
        )

        assertTrue(cards.any { it.question == "definition Índice" && it.answer == "Uma estrutura que acelera buscas" })
        assertTrue(cards.any { it.question == "definition NoSQL" && it.answer == "Bancos sem esquema fixo" })
    }

    @Test
    fun definitionsAreRecognizedInTheThreeLanguagesOfTheApp() {
        val notes = "Osmosis is the movement of water. An index is used to speed up searches. " +
            "Los ribosomas son estructuras que fabrican proteínas. El núcleo es el centro de la célula"
        val questions = StudyNotesFlashcards.build(
            this.request(FlashcardStudyMetadata(this.first, notes, 30, 1)), FakeStudyNotesTexts
        ).map { it.question }

        assertTrue("definition Osmosis" in questions)
        assertTrue("purpose An index" in questions)
        assertTrue("plural definition Los ribosomas" in questions)
        assertTrue("definition El núcleo" in questions)
    }

    @Test
    fun theProgressCardUsesEveryStudyIncludingThoseWithoutNotes() {
        val cards = StudyNotesFlashcards.build(
            this.request(
                FlashcardStudyMetadata(this.last, "Transações garantem atomicidade entre várias operações do banco.", 25, 1),
                FlashcardStudyMetadata(this.first, "", 75, 3)
            ),
            FakeStudyNotesTexts
        )
        val progress = cards.single { it.question == "progress Database" }

        assertEquals("2 studies, 4 sessions, 100 minutes, 2026-12-01 to 2026-12-07", progress.answer)
        assertTrue(cards.any { it.question == "studied Database on 2026-12-07" })
        assertTrue(cards.none { it.question.contains("2026-12-01") })
    }

    @Test
    fun longSentencesBecomeGapsWithTheirMostSpecificWordHidden() {
        val cards = StudyNotesFlashcards.build(
            this.request(FlashcardStudyMetadata(this.first, "Usei normalização para remover dados duplicados das tabelas", 30, 1)),
            FakeStudyNotesTexts
        )
        val gap = cards.single { it.question.startsWith("gap ") }

        assertEquals("gap Usei _____ para remover dados duplicados das tabelas", gap.question)
        assertTrue(gap.answer.startsWith("normalização"))
    }

    @Test
    fun withoutNotesThereAreStillThreeCardsAboutTheSubject() {
        val cards = StudyNotesFlashcards.build(this.request(), FakeStudyNotesTexts)

        assertEquals(3, cards.size)
        assertTrue(cards.all { it.question.contains("Database") })
    }

    @Test
    fun theCardCountIsRespected() {
        val notes = (1..30).joinToString(". ") { "Conceito$it é a definição número $it" }
        val cards = StudyNotesFlashcards.build(
            this.request(FlashcardStudyMetadata(this.first, notes, 30, 1)).copy(cardCount = 5),
            FakeStudyNotesTexts
        )

        assertEquals(5, cards.size)
    }
}

/** Texts that only show which one was chosen; the real ones are checked in StudyNotesTextsTest. */
private object FakeStudyNotesTexts : StudyNotesTexts {
    override val locale: Locale = Locale.ROOT

    override fun meaning(term: String) = "meaning $term"
    override fun purpose(term: String) = "purpose $term"
    override fun pluralDefinition(term: String) = "plural definition $term"
    override fun definition(term: String) = "definition $term"
    override fun gap(sentence: String) = "gap $sentence"
    override fun studiedOn(subject: String, date: LocalDate) = "studied $subject on $date"
    override fun progressQuestion(subject: String) = "progress $subject"
    override fun progressAnswer(progress: StudyNotesProgress) =
        "${progress.studies} studies, ${progress.sessions} sessions, ${progress.minutes} minutes, " +
            "${progress.firstDay} to ${progress.lastDay}"
    override fun reflections(subject: String) = listOf("idea $subject", "explain $subject", "doubt $subject")
    override fun withoutNotes(subject: String) = "no notes $subject"
}
