package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.MAX_DESCRIPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private const val MAX_PREVIOUS_QUESTIONS = 40

/** [failure] explains why new questions could not be added. The saved [cards] can still be reviewed. */
internal data class FlashcardReviewDeck(val cards: List<StoredFlashcard>, val failure: Throwable?)

internal class FlashcardReviewLoader(
    private val studyRepository: StudyRepository,
    private val flashcardGenerator: FlashcardGenerator?
) {
    /**
     * [onSelected] receives the saved cards that can be reviewed while new questions are generated. The returned
     * deck keeps them first, in the same order.
     */
    suspend fun load(
        subject: String,
        onSelected: (FlashcardReviewState, List<StoredFlashcard>) -> Unit = { _, _ -> }
    ): FlashcardReviewDeck {
        val state = this.studyRepository.flashcardReviewState(subject)
        val selected = FlashcardReviewPlanner.select(state)
        val missing = state.settings.cardCount - selected.size

        if (missing <= 0 || this.flashcardGenerator == null) {
            return FlashcardReviewDeck(FlashcardReviewPlanner.fill(state, selected), failure = null)
        }

        onSelected(state, selected)

        // Keep cards that already used the quota, even if the screen closes while they are being prepared.
        val generated = withContext(NonCancellable) {
            this@FlashcardReviewLoader.generateAndSave(subject, state, missing)
        }
        val cards = FlashcardReviewPlanner.separateRelated(selected, generated.getOrDefault(emptyList()))

        return FlashcardReviewDeck(FlashcardReviewPlanner.fill(state, cards), generated.exceptionOrNull())
    }

    private suspend fun generateAndSave(
        subject: String, state: FlashcardReviewState, count: Int
    ): Result<List<StoredFlashcard>> {
        val request = this.request(subject, state, count)
        var result = this.generate(request)
        val reason = (result.exceptionOrNull() as? FlashcardGenerationFailure)?.reason

        // The studies alone still support the review when the remembered Notion connection is gone.
        if (reason == FlashcardGenerationError.NOTION_MISSING || reason == FlashcardGenerationError.NOTION_RECONNECT) {
            result = this.generate(request.copy(notionConnectionId = null, notionPageIds = emptyList()))
        }

        val cards = this.newCards(subject, state, result.getOrElse { return Result.failure(it) }).take(count)

        if (cards.isEmpty() || !this.studyRepository.saveGeneratedFlashcards(cards)) {
            return Result.failure(FlashcardGenerationFailure(FlashcardGenerationError.REMOTE))
        }

        return Result.success(cards)
    }

    private fun newCards(
        subject: String, state: FlashcardReviewState, generated: List<Flashcard>
    ): List<StoredFlashcard> {
        val knownQuestions = state.cards.map { it.question }.toMutableList()

        return generated.mapNotNull { card ->
            val question = card.question.trim()

            if (knownQuestions.any { FlashcardSimilarity.isSameQuestion(it, question) }) return@mapNotNull null

            knownQuestions += question
            StoredFlashcard(
                subject.trim(), question, card.answer.trim(), wrongOptions = card.wrongOptions.map { it.trim() }
            )
        }
    }

    private suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>> = try {
        checkNotNull(this.flashcardGenerator).generate(request)
    } catch (failure: Exception) {
        Result.failure(failure)
    }

    private fun request(subject: String, state: FlashcardReviewState, count: Int): FlashcardGenerationRequest {
        val prepared = prepareStudyFlashcardRequest(subject, this.studyRepository.forSubject(subject)).request
        val usesNotion = prepared.studies.isNotEmpty() && state.settings.notionPageIds.isNotEmpty()

        return prepared.copy(
            notionConnectionId = state.settings.notionConnectionId.takeIf { usesNotion },
            notionPageIds = if (usesNotion) state.settings.notionPageIds else emptyList(),
            cardCount = count,
            previousQuestions = this.previousQuestions(state)
        )
    }

    private fun previousQuestions(state: FlashcardReviewState): List<String> {
        var remainingCharacters = MAX_DESCRIPTION_LENGTH * 4

        return state.cards
            .sortedByDescending { state.ratings[it.id]?.reviewedAtMillis ?: Long.MAX_VALUE }
            .map { it.question }
            .takeWhile { question ->
                remainingCharacters -= question.length
                remainingCharacters >= 0
            }
            .take(MAX_PREVIOUS_QUESTIONS)
    }
}
