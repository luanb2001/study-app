package com.example.myapplication.feature.study.domain.model

import java.util.UUID

data class StoredFlashcard(
    val subject: String,
    val question: String,
    val answer: String,
    val id: String = UUID.randomUUID().toString()
) {
    fun isValid(): Boolean = isValidStudySubject(this.subject) && this.question.isNotBlank() &&
        this.question.length <= 500 && this.answer.isNotBlank() && this.answer.length <= 2000 &&
        listOf(this.subject, this.question, this.answer).none { '\u0000' in it }
}
