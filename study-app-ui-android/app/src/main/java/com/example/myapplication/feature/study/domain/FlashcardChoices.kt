package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.MAX_OPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.WRONG_OPTION_COUNT
import com.example.myapplication.feature.study.domain.model.areValidWrongOptions
import kotlin.random.Random

data class FlashcardChoices(val options: List<String>, val correctIndex: Int)

/**
 * Never borrows answers of other questions: they would not fit this one. A card without its own wrong options
 * is reviewed by revealing the answer.
 */
object FlashcardChoiceBuilder {

    fun build(card: Flashcard, seed: Int): FlashcardChoices? {
        val answer = choiceAnswer(card) ?: return null
        val wrong = card.wrongOptions.map { it.trim() }

        if (wrong.size != WRONG_OPTION_COUNT || !areValidWrongOptions(answer, wrong)) return null

        val options = (wrong + answer).shuffled(Random(seed * 31 + card.question.hashCode()))

        return FlashcardChoices(options, options.indexOf(answer))
    }
}

fun choiceAnswer(card: Flashcard): String? {
    val answer = card.answer.trim()

    if (answer.length <= MAX_OPTION_LENGTH) return answer

    return card.shortAnswer?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_OPTION_LENGTH }
}
