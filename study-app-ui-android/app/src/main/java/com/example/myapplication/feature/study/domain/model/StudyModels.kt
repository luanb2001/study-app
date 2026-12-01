package com.example.myapplication.feature.study.domain.model

import java.time.LocalDate
import java.util.UUID

const val MAX_TIMER_MINUTES = 1_440
const val MAX_SUBJECT_LENGTH = 120
const val MAX_DESCRIPTION_LENGTH = 2_000

fun isValidStudySubject(subject: String): Boolean =
    subject.isNotBlank() && subject.length <= MAX_SUBJECT_LENGTH

fun isValidStudyDescription(description: String): Boolean = description.length <= MAX_DESCRIPTION_LENGTH

fun fitsStudyDuration(studyMinutes: Int, sessions: Int, completedMinutes: Int = 0): Boolean =
    studyMinutes in 1..MAX_TIMER_MINUTES && sessions > 0 && completedMinutes >= 0 &&
        completedMinutes + studyMinutes.toLong() * sessions <= MAX_TIMER_MINUTES

data class StudyEntry(
    val date: LocalDate,
    val subject: String,
    val description: String,
    val durationMinutes: Int,
    val sessionCount: Int = 1,
    val id: String = UUID.randomUUID().toString()
)

data class ScheduledStudy(
    val date: LocalDate,
    val subject: String,
    val sessionCount: Int,
    val studyMinutes: Int,
    val breakMinutes: Int,
    val id: String = UUID.randomUUID().toString()
)

data class ReviewSchedule(
    val subject: String,
    val dueDate: LocalDate,
    val intervalIndex: Int,
    val id: String = UUID.randomUUID().toString()
)

enum class ReviewDifficulty {
    AGAIN,
    HARD,
    EASY
}

data class StudyProgressSummary(
    val streakDays: Int,
    val monthlyStudyHours: Int,
    val subjectCount: Int
)
