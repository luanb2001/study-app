package com.example.myapplication.feature.study.domain

import java.time.LocalDate
import java.util.Locale

/** What [StudyNotesFlashcards] writes on the cards, in the language of the app. */
internal interface StudyNotesTexts {
    val locale: Locale

    fun meaning(term: String): String
    fun purpose(term: String): String
    fun pluralDefinition(term: String): String
    fun definition(term: String): String
    fun gap(sentence: String): String
    fun studiedOn(subject: String, date: LocalDate): String
    fun progressQuestion(subject: String): String
    fun progressAnswer(progress: StudyNotesProgress): String
    fun reflections(subject: String): List<String>
    fun withoutNotes(subject: String): String
}

internal data class StudyNotesProgress(
    val studies: Int,
    val sessions: Int,
    val minutes: Int,
    val firstDay: LocalDate,
    val lastDay: LocalDate
)
