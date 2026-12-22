package com.example.myapplication.feature.study.domain.model

import java.util.Locale
import java.util.UUID

const val WRONG_OPTION_COUNT = 3
const val MAX_OPTION_LENGTH = 300

/** [wrongOptions] holds the three wrong choices of a multiple-choice question, or none for older cards. */
data class StoredFlashcard(
    val subject: String,
    val question: String,
    val answer: String,
    val id: String = UUID.randomUUID().toString(),
    val wrongOptions: List<String> = emptyList()
) {
    fun isValid(): Boolean = isValidStudySubject(this.subject) && this.question.isNotBlank() &&
        this.question.length <= 500 && this.answer.isNotBlank() && this.answer.length <= 2000 &&
        listOf(this.subject, this.question, this.answer).none { '\u0000' in it } &&
        areValidWrongOptions(this.answer, this.wrongOptions)
}

/** None, or three different choices that also differ from the right answer. */
fun areValidWrongOptions(answer: String, wrongOptions: List<String>): Boolean {

    if (wrongOptions.isEmpty()) return true

    if (wrongOptions.size != WRONG_OPTION_COUNT) return false

    val valid = wrongOptions.all { it.isNotBlank() && it.length <= MAX_OPTION_LENGTH && '\u0000' !in it }
    val choices = (wrongOptions + answer).map { it.trim().lowercase(Locale.ROOT) }

    return valid && choices.distinct().size == choices.size
}
