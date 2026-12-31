package com.example.myapplication.feature.study.domain.repository

import com.example.myapplication.feature.study.domain.FlashcardRefreshChange
import com.example.myapplication.feature.study.domain.FlashcardReviewResult
import com.example.myapplication.feature.study.domain.FlashcardReviewState
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.StudyProgressSummary
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import java.time.LocalDate

interface StudyRepository {
    fun flashcards(): List<StoredFlashcard>

    suspend fun saveFlashcard(card: StoredFlashcard, creating: Boolean): Boolean

    suspend fun saveGeneratedFlashcards(cards: List<StoredFlashcard>): Boolean

    suspend fun deleteFlashcard(id: String): Boolean

    suspend fun applyFlashcardRefresh(changes: List<FlashcardRefreshChange>): Boolean = false

    suspend fun flashcardReviewState(subject: String): FlashcardReviewState

    fun subjectNotionSources(): List<SubjectNotionSource>

    suspend fun linkNotionPage(subject: String, connectionId: String, pageId: String, pageTitle: String): Boolean

    suspend fun unlinkNotionPage(id: String): Boolean

    suspend fun replaceNotionPages(subject: String, connectionId: String, pages: Map<String, String>): Boolean

    /** Applied at most once per session. Returns null when the local write needs a retry. */
    suspend fun completeFlashcardReview(
        sessionId: String, subject: String, ratings: Map<String, ReviewDifficulty>, durationMinutes: Int,
        extraPart: Boolean = false
    ): FlashcardReviewResult?

    // Backend: GET /api/studies
    fun all(): List<StudyEntry>

    // Backend: GET /api/studies/scheduled
    fun scheduled(): List<ScheduledStudy>

    // Backend: GET /api/reviews?dueOnOrBefore={date}
    fun dueReviews(today: LocalDate = LocalDate.now()): List<ReviewSchedule>

    fun reviewSchedules(): List<ReviewSchedule>

    // Backend: GET /api/studies/summary
    fun progressSummary(): StudyProgressSummary

    // Backend: GET /api/subjects/{subjectId}/studies
    fun forSubject(subject: String): List<StudyEntry>

    // Backend: POST /api/studies or POST /api/reviews/{reviewId}/complete
    fun recordStudy(entry: StudyEntry, isReview: Boolean = false)

    /** Saved at most once per entry ID. Returns false when the form needs a retry. */
    suspend fun recordManualStudy(entry: StudyEntry): Boolean

    suspend fun completePomodoro(entry: StudyEntry, isReview: Boolean, scheduledStudyId: String): Boolean

    fun completeFlashcardReview(
        subject: String,
        difficulty: ReviewDifficulty
    ): ReviewSchedule

    // Returns false when the local write needs a retry.
    suspend fun schedule(study: ScheduledStudy): Boolean

    suspend fun rescheduleReview(reviewId: String, newDate: LocalDate): Boolean

    suspend fun deleteStudy(studyId: String): Boolean

    suspend fun cancelScheduledStudy(studyId: String): Boolean
}
