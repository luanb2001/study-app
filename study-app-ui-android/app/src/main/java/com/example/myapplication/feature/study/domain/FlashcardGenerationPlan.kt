package com.example.myapplication.feature.study.domain

import kotlinx.coroutines.CancellationException

/** The server divides "all the content" into at most this many parts, one call each. */
const val MAX_GENERATION_PARTS = 3

/**
 * How many questions to generate. Up to 20 fit in one call; 30 takes two, the second asking for more
 * questions on the same material; [ALL_CONTENT] takes one call per part of the material.
 */
enum class FlashcardGenerationPlan(val maxCards: Int?, val maxCalls: Int) {
    UP_TO_10(10, 1),
    UP_TO_20(20, 1),
    UP_TO_30(30, 2),
    ALL_CONTENT(null, MAX_GENERATION_PARTS);

    /**
     * Whether the material holds more questions than the choice below this one, so the choice is worth
     * offering. "Up to 10" and "all the content" always fit; without an estimate (offline) every choice does.
     */
    fun fits(size: FlashcardMaterialSize?): Boolean {
        val maxCards = this.maxCards ?: return true

        return size == null || maxCards <= PLAN_STEP || size.estimatedCards > maxCards - PLAN_STEP
    }

    /** The generations this choice uses: "all the content" uses one per part of the material, once known. */
    fun calls(size: FlashcardMaterialSize?): Int =
        if (this == ALL_CONTENT) size?.partCount?.coerceIn(1, MAX_GENERATION_PARTS) ?: this.maxCalls else this.maxCalls
}

/** The choices go 10 by 10. */
private const val PLAN_STEP = 10

/** About how many questions the material holds, and in how many parts "all the content" is made. */
data class FlashcardMaterialSize(val estimatedCards: Int, val partCount: Int)

/** The cards of one part, and how many parts the material has (1 when it was not split). */
data class FlashcardPart(val cards: List<Flashcard>, val part: Int, val partCount: Int)

/** How many generations the server can still make today, out of [dailyLimit]. */
data class FlashcardGenerationQuota(val remaining: Int, val dailyLimit: Int)

/**
 * The cards of a planned generation. When a later part failed, the cards of the parts already made stay,
 * so they can still be checked and saved; [failure] tells why the rest is missing.
 */
data class PlannedFlashcards(
    val cards: List<Flashcard>,
    val partsDone: Int,
    val partCount: Int,
    val failure: Throwable? = null
) {
    val complete: Boolean get() = this.partsDone >= this.partCount
}

object FlashcardPlannedGeneration {
    /**
     * Runs [request]'s plan with [flashcardGenerator], one call after the other. A failure in the first call
     * fails the whole generation; a later one keeps what was made. [onPart] tells which call is running.
     */
    suspend fun generate(
        flashcardGenerator: FlashcardGenerator,
        request: FlashcardGenerationRequest,
        onPart: (part: Int, partCount: Int) -> Unit = { _, _ -> }
    ): Result<PlannedFlashcards> {
        val plan = request.plan

        if (plan == null || plan.maxCalls == 1) {
            val single = request.copy(cardCount = plan?.maxCards ?: request.cardCount, plan = null)
            return this.safely { flashcardGenerator.generate(single) }
                .map { cards -> PlannedFlashcards(cards, 1, 1) }
        }

        val split = plan == FlashcardGenerationPlan.ALL_CONTENT
        onPart(1, plan.maxCalls)
        // The first call asks for as many questions as one call holds; split parts get the count of their part.
        val first = this.safely {
            flashcardGenerator.generatePart(request.copy(cardCount = MAX_FLASHCARD_COUNT, plan = null), 1, split)
        }.getOrElse { return Result.failure(it) }
        val partCount = if (split) first.partCount.coerceIn(1, MAX_GENERATION_PARTS) else plan.maxCalls
        var cards = this.distinct(first.cards, emptyList())
        var partsDone = 1

        while (partsDone < partCount) {
            val part = partsDone + 1
            onPart(part, partCount)
            val count = if (split) MAX_FLASHCARD_COUNT else (plan.maxCards ?: 0) - MAX_FLASHCARD_COUNT
            val next = request.copy(
                cardCount = count.coerceIn(1, MAX_FLASHCARD_COUNT),
                previousQuestions = this.previousQuestions(cards, request.previousQuestions),
                plan = null
            )
            val result = this.safely { flashcardGenerator.generatePart(next, part, split) }
            val failure = result.exceptionOrNull()

            if (failure != null) {
                return Result.success(PlannedFlashcards(cards, partsDone, partCount, failure))
            }

            cards = cards + this.distinct(result.getOrThrow().cards, cards)
            partsDone = part
        }

        return Result.success(PlannedFlashcards(cards, partsDone, partCount))
    }

    /** The newest questions first, so the server avoids repeating what this generation just made. */
    private fun previousQuestions(cards: List<Flashcard>, earlier: List<String>): List<String> =
        (cards.reversed().map { it.question } + earlier).distinct().take(MAX_PREVIOUS_QUESTIONS)

    private fun distinct(cards: List<Flashcard>, existing: List<Flashcard>): List<Flashcard> {
        val seen = existing.map { this.key(it.question) }.toMutableSet()
        return cards.filter { seen.add(this.key(it.question)) }
    }

    private fun key(question: String): String = question.trim().lowercase()

    private suspend fun <T> safely(call: suspend () -> Result<T>): Result<T> {
        val result = try {
            call()
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            Result.failure(failure)
        }
        (result.exceptionOrNull() as? CancellationException)?.let { throw it }
        return result
    }
}
