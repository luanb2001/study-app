package com.example.myapplication

import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardMaterialSize
import com.example.myapplication.feature.study.domain.FlashcardStudyAvailability
import com.example.myapplication.feature.study.domain.FlashcardStudyCheck
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardStudyCheckTest {
    private val described = listOf(StudyEntry(LocalDate.of(2026, 12, 30), "Física", "Forças.", 25))
    private val reviewed = listOf(StudyEntry(LocalDate.of(2026, 12, 30), "Física", "", 5))
    private val sources = listOf(SubjectNotionSource("id", "Física", "conta", "pagina", "Leis"))

    @Test
    fun fiveSavedCardsAreEnoughEvenSignedOut() {
        assertEquals(FlashcardStudyAvailability.SavedCards, FlashcardStudyCheck.local(5, emptyList(), emptyList(), false))
        assertEquals(FlashcardStudyAvailability.SignedOut, FlashcardStudyCheck.local(4, this.described, this.sources, false))
    }

    @Test
    fun theServerIsAskedOnlyWhenThereIsTextToMeasure() {
        // A flashcard review is recorded without a description, so it is not material.
        assertEquals(FlashcardStudyAvailability.NoMaterial, FlashcardStudyCheck.local(0, this.reviewed, emptyList(), true))
        assertNull(FlashcardStudyCheck.local(0, this.described, emptyList(), true))
        assertNull(FlashcardStudyCheck.local(0, emptyList(), this.sources, true))
    }

    @Test
    fun theMaterialNeedsToHoldFiveQuestions() {
        assertEquals(FlashcardStudyAvailability.TooLittle, this.measure(FakeGenerator { this.size(4) }))
        assertEquals(FlashcardStudyAvailability.Material(5), this.measure(FakeGenerator { this.size(5) }))
    }

    @Test
    fun aLostNotionConnectionLeavesTheStudiesToBeMeasured() {
        val lost = Result.failure<FlashcardMaterialSize>(
            FlashcardGenerationFailure(FlashcardGenerationError.NOTION_MISSING)
        )
        val generator = FakeGenerator { if (it.notionPages.isEmpty()) this.size(6) else lost }

        assertEquals(FlashcardStudyAvailability.Material(6), this.measure(generator))
        assertEquals(listOf(listOf(NotionPageLink("conta", "pagina")), emptyList()), generator.requests.map { it.notionPages })
        // Without a study to fall back on, the failure is told.
        assertTrue(this.measure(generator, emptyList()) is FlashcardStudyAvailability.CheckFailed)
    }

    private fun size(cards: Int) = Result.success(FlashcardMaterialSize(cards, 1))

    private fun measure(generator: FakeGenerator, studies: List<StudyEntry> = this.described) = runBlocking {
        FlashcardStudyCheck.measure("Física", studies, this@FlashcardStudyCheckTest.sources, generator)
    }

    private class FakeGenerator(
        private val answer: (FlashcardGenerationRequest) -> Result<FlashcardMaterialSize>
    ) : FlashcardGenerator {
        val requests = mutableListOf<FlashcardGenerationRequest>()

        override suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>> =
            error("Conferir o conteúdo não pode gerar cartões.")

        override suspend fun flashcardMaterialSize(request: FlashcardGenerationRequest): Result<FlashcardMaterialSize> {
            this.requests += request
            return this.answer(request)
        }
    }
}
