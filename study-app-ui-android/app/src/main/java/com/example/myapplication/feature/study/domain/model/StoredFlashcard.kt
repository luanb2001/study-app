package com.example.myapplication.feature.study.domain.model

import java.time.Instant
import java.util.Locale
import java.util.UUID

const val WRONG_OPTION_COUNT = 3
const val MAX_OPTION_LENGTH = 300

/**
 * [wrongOptions] holds the three wrong choices of a multiple-choice question, or none for older cards.
 * [shortAnswer] stands for an [answer] too long to be a choice; the full answer is shown after choosing.
 * [sourcePageId] and [sourceEditedAt] name the Notion page a generated card came from and when that page had
 * last been edited. A card written or edited by hand has neither, so it is never marked or replaced.
 */
data class StoredFlashcard(
    val subject: String,
    val question: String,
    val answer: String,
    val id: String = UUID.randomUUID().toString(),
    val wrongOptions: List<String> = emptyList(),
    val shortAnswer: String? = null,
    val sourcePageId: String? = null,
    val sourceEditedAt: Instant? = null
) {
    /** True for a card generated from a Notion page, whose page can be checked for later edits. */
    val hasNotionSource: Boolean get() = this.sourcePageId != null && this.sourceEditedAt != null

    fun isValid(): Boolean = isValidStudySubject(this.subject) && this.question.isNotBlank() &&
        this.question.length <= 500 && this.answer.isNotBlank() && this.answer.length <= 2000 &&
        listOf(this.subject, this.question, this.answer).none { '\u0000' in it } &&
        isValidShortAnswer(this.shortAnswer) &&
        areValidWrongOptions(this.answer, this.wrongOptions, this.shortAnswer) &&
        isValidNotionSource(this.sourcePageId, this.sourceEditedAt)
}

/** None, or a page ID with the time the page had last been edited. */
fun isValidNotionSource(pageId: String?, editedAt: Instant?): Boolean = when {
    pageId == null && editedAt == null -> true
    pageId == null || editedAt == null -> false
    else -> runCatching { UUID.fromString(pageId).toString() == pageId }.getOrDefault(false)
}

/** Absent, or a real text that fits among the choices. */
fun isValidShortAnswer(shortAnswer: String?): Boolean =
    shortAnswer == null || (shortAnswer.isNotBlank() && shortAnswer.length <= MAX_OPTION_LENGTH && '\u0000' !in shortAnswer)

/** None, or three different choices that also differ from the right answer and its short version. */
fun areValidWrongOptions(answer: String, wrongOptions: List<String>, shortAnswer: String? = null): Boolean {

    if (wrongOptions.isEmpty()) return true

    if (wrongOptions.size != WRONG_OPTION_COUNT) return false

    val valid = wrongOptions.all { it.isNotBlank() && it.length <= MAX_OPTION_LENGTH && '\u0000' !in it }
    val right = listOfNotNull(answer, shortAnswer).map { it.trim().lowercase(Locale.ROOT) }.toSet()
    val wrong = wrongOptions.map { it.trim().lowercase(Locale.ROOT) }

    return valid && wrong.distinct().size == wrong.size && wrong.none { it in right }
}
