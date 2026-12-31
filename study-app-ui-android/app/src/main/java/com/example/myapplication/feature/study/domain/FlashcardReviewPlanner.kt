package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource

data class FlashcardRating(val difficulty: ReviewDifficulty, val reviewedAtMillis: Long)

data class FlashcardReviewSettings(
    val cardCount: Int = DEFAULT_FLASHCARD_COUNT
)

data class FlashcardReviewState(
    val cards: List<StoredFlashcard>,
    val ratings: Map<String, FlashcardRating>,
    val settings: FlashcardReviewSettings,
    val notionSources: List<SubjectNotionSource> = emptyList()
)

data class FlashcardReviewResult(val schedule: ReviewSchedule, val nextCardCount: Int)

object FlashcardReviewPlanner {
    const val EXTRA_PART_SIZE = 10
    private const val MIN_CARDS = 5
    private const val COUNT_STEP = 2
    private const val MILLIS_PER_MINUTE = 60_000L

    const val MAX_CARD_MILLIS = 3 * MILLIS_PER_MINUTE

    fun studyMinutes(activeMillis: Long): Int =
        ((activeMillis + MILLIS_PER_MINUTE / 2) / MILLIS_PER_MINUTE).coerceIn(1L, MAX_TIMER_MINUTES.toLong()).toInt()

    fun select(state: FlashcardReviewState): List<StoredFlashcard> {
        val count = state.settings.cardCount
        val difficult = state.cards
            .filter { state.ratings[it.id]?.difficulty in setOf(ReviewDifficulty.AGAIN, ReviewDifficulty.HARD) }
            .sortedWith(
                compareBy({ state.ratings.getValue(it.id).difficulty }, { state.ratings.getValue(it.id).reviewedAtMillis })
            )
            .take(count / 2)
        val unseen = state.cards.filter { it.id !in state.ratings }

        return this.separateRelated(emptyList(), (difficult + unseen).take(count))
    }

    fun nextPart(state: FlashcardReviewState, shownIds: Set<String>): List<StoredFlashcard> {
        val available = state.cards.filter { it.id !in shownIds }
        val unseen = available.filter { it.id !in state.ratings }
        val difficult = available
            .filter { state.ratings[it.id]?.difficulty in setOf(ReviewDifficulty.AGAIN, ReviewDifficulty.HARD) }
            .sortedWith(
                compareBy({ state.ratings.getValue(it.id).difficulty }, { state.ratings.getValue(it.id).reviewedAtMillis })
            )

        return this.separateRelated(emptyList(), (unseen + difficult).take(EXTRA_PART_SIZE))
    }

    fun fill(state: FlashcardReviewState, selected: List<StoredFlashcard>): List<StoredFlashcard> {
        val selectedIds = selected.map { it.id }.toSet()
        val remaining = state.cards
            .filter { it.id !in selectedIds }
            .sortedBy { state.ratings[it.id]?.reviewedAtMillis ?: 0L }

        return this.separateRelated(selected, remaining.take((state.settings.cardCount - selected.size).coerceAtLeast(0)))
    }

    fun separateRelated(current: List<StoredFlashcard>, cards: List<StoredFlashcard>): List<StoredFlashcard> {
        val ordered = current.toMutableList()
        val remaining = cards.toMutableList()

        while (remaining.isNotEmpty()) {
            val last = ordered.lastOrNull()
            val next = remaining.indexOfFirst { card ->
                last == null || !FlashcardSimilarity.isRelatedQuestion(last.question, card.question)
            }
            ordered += remaining.removeAt(next.coerceAtLeast(0))
        }

        return ordered
    }

    fun outcome(ratings: Collection<ReviewDifficulty>): ReviewDifficulty {
        require(ratings.isNotEmpty())
        val again = ratings.count { it == ReviewDifficulty.AGAIN }
        val difficult = ratings.count { it != ReviewDifficulty.EASY }

        return when {
            again * 3 >= ratings.size -> ReviewDifficulty.AGAIN
            difficult * 2 >= ratings.size -> ReviewDifficulty.HARD
            else -> ReviewDifficulty.EASY
        }
    }

    fun nextCardCount(current: Int, ratings: Collection<ReviewDifficulty>): Int {
        val easy = ratings.count { it == ReviewDifficulty.EASY }
        val change = when {
            this.outcome(ratings) != ReviewDifficulty.EASY -> COUNT_STEP
            easy * 5 >= ratings.size * 4 -> -COUNT_STEP
            else -> 0
        }

        return (current + change).coerceIn(MIN_CARDS, MAX_FLASHCARD_COUNT)
    }
}
