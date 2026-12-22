package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.MAX_DESCRIPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.MAX_OPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.WRONG_OPTION_COUNT
import com.example.myapplication.feature.study.domain.model.areValidWrongOptions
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

        if (this.flashcardGenerator == null) {
            return FlashcardReviewDeck(FlashcardReviewPlanner.fill(state, selected), failure = null)
        }

        if (missing <= 0 && selected.none { this.needsWrongOptions(it) }) {
            return FlashcardReviewDeck(FlashcardReviewPlanner.fill(state, selected), failure = null)
        }

        onSelected(state, selected)

        // Keep what already used the quota, even if the screen closes while it is being prepared.
        return withContext(NonCancellable) {
            val generated = if (missing > 0) {
                this@FlashcardReviewLoader.generateAndSave(subject, state, missing)
            } else {
                Result.success(emptyList())
            }
            val cards = FlashcardReviewPlanner.fill(
                state, FlashcardReviewPlanner.separateRelated(selected, generated.getOrDefault(emptyList()))
            )

            FlashcardReviewDeck(
                this@FlashcardReviewLoader.withWrongOptions(subject, cards), generated.exceptionOrNull()
            )
        }
    }

    /** Cards saved before multiple choice, whose answer is short enough to be one of the choices. */
    private fun needsWrongOptions(card: StoredFlashcard) =
        card.wrongOptions.isEmpty() && card.answer.trim().length <= MAX_OPTION_LENGTH

    /**
     * Asks the wrong options of the [cards] that have none and saves them, so each card asks only once. A card
     * that does not get them, or a failed request, keeps the card as it was.
     */
    private suspend fun withWrongOptions(subject: String, cards: List<StoredFlashcard>): List<StoredFlashcard> {
        val pending = cards.filter { this.needsWrongOptions(it) }.take(MAX_FLASHCARD_COUNT)

        if (pending.isEmpty()) return cards

        val studies = prepareStudyFlashcardRequest(subject, this.studyRepository.forSubject(subject)).request.studies
        val completed = checkNotNull(this.flashcardGenerator)
            .completeWrongOptions(subject.trim(), pending.map { Flashcard(it.question.trim(), it.answer.trim()) }, studies)
            .getOrElse { return cards }
        val updated = mutableMapOf<String, StoredFlashcard>()
        // A card edited or deleted while the options were written keeps the user's change.
        val current = this.studyRepository.flashcardReviewState(subject).cards.associateBy { it.id }

        for (card in pending) {

            if (current[card.id] != card) continue

            val options = completed
                .firstOrNull { it.question.trim() == card.question.trim() && it.answer.trim() == card.answer.trim() }
                ?.wrongOptions
                ?.map { it.trim() }
                ?: continue

            if (options.size != WRONG_OPTION_COUNT || !areValidWrongOptions(card.answer.trim(), options)) continue

            val withOptions = card.copy(wrongOptions = options)

            if (this.studyRepository.saveFlashcard(withOptions, creating = false)) updated[card.id] = withOptions
        }

        return cards.map { updated[it.id] ?: it }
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
