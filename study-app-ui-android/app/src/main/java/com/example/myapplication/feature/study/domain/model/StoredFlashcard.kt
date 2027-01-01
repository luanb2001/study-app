package com.example.myapplication.feature.study.domain.model

import java.time.Instant
import java.util.Locale
import java.util.UUID

const val WRONG_OPTION_COUNT = 3
const val MAX_OPTION_LENGTH = 300
const val MAX_EXPLANATION_LENGTH = 300

/**
 * A card written or edited by hand must have no source, otherwise a refresh could replace it.
 * [explanations] are why the answer is right, then why each of [wrongOptions] is wrong, in their order.
 */
data class StoredFlashcard(
    val subject: String,
    val question: String,
    val answer: String,
    val id: String = UUID.randomUUID().toString(),
    val wrongOptions: List<String> = emptyList(),
    val shortAnswer: String? = null,
    val sourcePageId: String? = null,
    val sourceEditedAt: Instant? = null,
    val explanations: List<String> = emptyList()
) {
    val hasNotionSource: Boolean get() = this.sourcePageId != null && this.sourceEditedAt != null

    fun isValid(): Boolean = isValidStudySubject(this.subject) && this.question.isNotBlank() &&
        this.question.length <= 500 && this.answer.isNotBlank() && this.answer.length <= 2000 &&
        listOf(this.subject, this.question, this.answer).none { '\u0000' in it } &&
        isValidShortAnswer(this.shortAnswer) &&
        areValidWrongOptions(this.answer, this.wrongOptions, this.shortAnswer) &&
        areValidExplanations(this.wrongOptions, this.explanations) &&
        isValidNotionSource(this.sourcePageId, this.sourceEditedAt)
}

fun isValidNotionSource(pageId: String?, editedAt: Instant?): Boolean = when {
    pageId == null && editedAt == null -> true
    pageId == null || editedAt == null -> false
    else -> runCatching { UUID.fromString(pageId).toString() == pageId }.getOrDefault(false)
}

fun isValidShortAnswer(shortAnswer: String?): Boolean =
    shortAnswer == null || (shortAnswer.isNotBlank() && shortAnswer.length <= MAX_OPTION_LENGTH && '\u0000' !in shortAnswer)

fun areValidExplanations(wrongOptions: List<String>, explanations: List<String>): Boolean =
    explanations.isEmpty() || (wrongOptions.size == WRONG_OPTION_COUNT && explanations.size == WRONG_OPTION_COUNT + 1 &&
        explanations.all { it.isNotBlank() && it.length <= MAX_EXPLANATION_LENGTH && '\u0000' !in it })

fun usableExplanations(wrongOptions: List<String>, explanations: List<String>): List<String> =
    explanations.map { it.trim() }.takeIf { areValidExplanations(wrongOptions, it) }.orEmpty()

fun areValidWrongOptions(answer: String, wrongOptions: List<String>, shortAnswer: String? = null): Boolean {

    if (wrongOptions.isEmpty()) return true

    if (wrongOptions.size != WRONG_OPTION_COUNT) return false

    val valid = wrongOptions.all { it.isNotBlank() && it.length <= MAX_OPTION_LENGTH && '\u0000' !in it }
    val right = listOfNotNull(answer, shortAnswer).map { it.trim().lowercase(Locale.ROOT) }.toSet()
    val wrong = wrongOptions.map { it.trim().lowercase(Locale.ROOT) }

    return valid && wrong.distinct().size == wrong.size && wrong.none { it in right }
}
