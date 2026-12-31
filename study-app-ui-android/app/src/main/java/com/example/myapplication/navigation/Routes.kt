package com.example.myapplication.navigation

import android.net.Uri

object Routes {
    const val HOME = "home"
    const val CALENDAR = "calendar"
    const val FLASHCARDS = "stored_flashcards"
    const val SUBJECTS = "subjects"
    const val PROFILE = "profile"
    const val NOTION_ACCOUNTS = "notion_accounts"
    const val START_STUDY = "start_study"
    const val REGISTER_STUDY = "register_study"
    const val SCHEDULE_STUDY = "schedule_study"
    const val SUBJECT_ARGUMENT = "subject"
    const val DURATION_ARGUMENT = "duration"
    const val BREAK_DURATION_ARGUMENT = "breakDuration"
    const val SESSIONS_ARGUMENT = "sessions"
    const val IS_REVIEW_ARGUMENT = "isReview"
    const val SCHEDULED_STUDY_ID_ARGUMENT = "scheduledStudyId"
    const val SUBJECT_DETAIL_PREFIX = "subject/"
    const val REVIEW_MODE_PREFIX = "review_mode/"
    const val POMODORO_PREFIX = "pomodoro/"
    const val FLASHCARD_REVIEW_PREFIX = "flashcard_review"
    const val GENERATED_FLASHCARDS_PREFIX = "generated_flashcards"
    const val FLASHCARD_STUDY_GENERATION_PREFIX = "flashcard_study_generation"
    const val SUBJECT_DETAIL = "$SUBJECT_DETAIL_PREFIX{$SUBJECT_ARGUMENT}"
    const val REVIEW_MODE = "$REVIEW_MODE_PREFIX{$SUBJECT_ARGUMENT}"
    const val FLASHCARD_REVIEW = "$FLASHCARD_REVIEW_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val GENERATED_FLASHCARDS = "$GENERATED_FLASHCARDS_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val FLASHCARD_STUDY_GENERATION =
        "$FLASHCARD_STUDY_GENERATION_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val FLASHCARD_GENERATION_PREFIX = "flashcard_generation"
    const val FLASHCARD_GENERATION = "$FLASHCARD_GENERATION_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val FLASHCARD_SUBJECT_PREFIX = "flashcard_subject"
    const val FLASHCARD_SUBJECT = "$FLASHCARD_SUBJECT_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val REGISTER_STUDY_WITH_SUBJECT = "$REGISTER_STUDY?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val SCHEDULE_STUDY_WITH_SUBJECT = "$SCHEDULE_STUDY?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val START_STUDY_WITH_SUBJECT = "$START_STUDY?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val POMODORO =
        "$POMODORO_PREFIX{$SUBJECT_ARGUMENT}?$DURATION_ARGUMENT={$DURATION_ARGUMENT}" +
            "&$BREAK_DURATION_ARGUMENT={$BREAK_DURATION_ARGUMENT}" +
            "&$SESSIONS_ARGUMENT={$SESSIONS_ARGUMENT}" +
            "&$IS_REVIEW_ARGUMENT={$IS_REVIEW_ARGUMENT}" +
            "&$SCHEDULED_STUDY_ID_ARGUMENT={$SCHEDULED_STUDY_ID_ARGUMENT}"

    fun subjectDetail(subject: String): String =
        "$SUBJECT_DETAIL_PREFIX${Uri.encode(subject)}"

    fun reviewMode(subject: String): String =
        "$REVIEW_MODE_PREFIX${Uri.encode(subject)}"

    fun registerStudy(subject: String): String =
        "$REGISTER_STUDY?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun scheduleStudy(subject: String): String =
        "$SCHEDULE_STUDY?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun startStudy(subject: String): String =
        "$START_STUDY?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun flashcardReview(subject: String): String =
        "$FLASHCARD_REVIEW_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun generatedFlashcards(subject: String): String =
        "$GENERATED_FLASHCARDS_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun flashcardStudyGeneration(subject: String): String =
        "$FLASHCARD_STUDY_GENERATION_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun flashcardGeneration(subject: String): String =
        "$FLASHCARD_GENERATION_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun flashcardSubject(subject: String): String =
        "$FLASHCARD_SUBJECT_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"
}
