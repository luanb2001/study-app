package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.MAX_OPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.WRONG_OPTION_COUNT
import com.example.myapplication.feature.study.domain.model.areValidWrongOptions
import kotlin.random.Random

/** The four choices of a question, already shuffled, and the position of the right one. */
data class FlashcardChoices(val options: List<String>, val correctIndex: Int)

/**
 * Builds the multiple-choice question of a card from its own wrong options. A card without them is reviewed
 * by revealing the answer: answers of other questions would be wrong choices that do not fit the question.
 * A long answer appears among the choices through its short version.
 */
object FlashcardChoiceBuilder {

    /** The same [seed] gives the same order, so the choices keep their place while the review is open. */
    fun build(card: Flashcard, seed: Int): FlashcardChoices? {
        val answer = choiceAnswer(card) ?: return null
        val wrong = card.wrongOptions.map { it.trim() }

        if (wrong.size != WRONG_OPTION_COUNT || !areValidWrongOptions(answer, wrong)) return null

        val options = (wrong + answer).shuffled(Random(seed * 31 + card.question.hashCode()))

        return FlashcardChoices(options, options.indexOf(answer))
    }
}

/**
 * The right choice as it is shown: the answer itself, or its short version when the answer is too long to be
 * a choice. Null when a long answer has no short version.
 */
fun choiceAnswer(card: Flashcard): String? {
    val answer = card.answer.trim()

    if (answer.length <= MAX_OPTION_LENGTH) return answer

    return card.shortAnswer?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_OPTION_LENGTH }
}
