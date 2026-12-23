package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.MAX_DESCRIPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.MAX_OPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.WRONG_OPTION_COUNT
import com.example.myapplication.feature.study.domain.model.areValidWrongOptions
import com.example.myapplication.feature.study.domain.model.isValidShortAnswer
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private const val MAX_PREVIOUS_QUESTIONS = 40
// Room for the studies (up to 8 000 characters) under the server's limit of 20 000.
private const val MAX_OPTION_REQUEST_CHARACTERS = 10_000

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
                this@FlashcardReviewLoader.withWrongOptions(subject, state, cards), generated.exceptionOrNull()
            )
        }
    }

    /** Cards saved before multiple choice. A long answer also gets a short version to be one of the choices. */
    private fun needsWrongOptions(card: StoredFlashcard) = card.wrongOptions.isEmpty()

    /** The first cards that fit one request; the server accepts at most 20 000 characters with the studies. */
    private fun requestBatch(cards: List<StoredFlashcard>): List<StoredFlashcard> {
        var remaining = MAX_OPTION_REQUEST_CHARACTERS

        return cards
            .filter { this.needsWrongOptions(it) }
            .take(MAX_FLASHCARD_COUNT)
            .takeWhile { card ->
                remaining -= card.question.trim().length + card.answer.trim().length
                remaining >= 0
            }
    }

    /**
     * Asks the wrong options of the [cards] that have none and saves them, so each card asks only once. A card
     * that does not get them, or a failed request, keeps the card as it was.
     */
    private suspend fun withWrongOptions(
        subject: String, state: FlashcardReviewState, cards: List<StoredFlashcard>
    ): List<StoredFlashcard> {
        val pending = this.requestBatch(cards)

        if (pending.isEmpty()) return cards

        val studies = prepareStudyFlashcardRequest(subject, this.studyRepository.forSubject(subject)).request.studies
        // The options come from the same material as the cards: the studies and the linked pages.
        val completed = checkNotNull(this.flashcardGenerator)
            .completeWrongOptions(
                subject.trim(), pending.map { Flashcard(it.question.trim(), it.answer.trim()) }, studies,
                this.notionPages(state)
            )
            .getOrElse { return cards }
        val updated = mutableMapOf<String, StoredFlashcard>()
        // A card edited or deleted while the options were written keeps the user's change.
        val current = this.studyRepository.flashcardReviewState(subject).cards.associateBy { it.id }

        for (card in pending) {

            if (current[card.id] != card) continue

            val result = completed
                .firstOrNull { it.question.trim() == card.question.trim() && it.answer.trim() == card.answer.trim() }
                ?: continue
            val options = result.wrongOptions.map { it.trim() }
            // Only an answer that does not fit among the choices keeps a short version.
            val shortAnswer = result.shortAnswer?.trim().takeIf { card.answer.trim().length > MAX_OPTION_LENGTH }

            if (card.answer.trim().length > MAX_OPTION_LENGTH && shortAnswer == null) continue

            if (options.size != WRONG_OPTION_COUNT || !isValidShortAnswer(shortAnswer) ||
                !areValidWrongOptions(card.answer.trim(), options, shortAnswer)
            ) {
                continue
            }

            val withOptions = card.copy(wrongOptions = options, shortAnswer = shortAnswer)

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
        if ((reason == FlashcardGenerationError.NOTION_MISSING || reason == FlashcardGenerationError.NOTION_RECONNECT) &&
            request.studies.isNotEmpty()
        ) {
            result = this.generate(request.copy(notionPages = emptyList()))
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
                subject.trim(), question, card.answer.trim(), wrongOptions = card.wrongOptions.map { it.trim() },
                sourcePageId = card.sourcePageId, sourceEditedAt = card.sourceEditedAt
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

        // Linked pages count even when no study of the subject has a description.
        return prepared.copy(
            notionPages = this.notionPages(state),
            cardCount = count,
            previousQuestions = this.previousQuestions(state)
        )
    }

    private fun notionPages(state: FlashcardReviewState): List<NotionPageLink> =
        state.notionSources.map { NotionPageLink(it.connectionId, it.pageId) }.take(MAX_NOTION_FLASHCARD_PAGES)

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
