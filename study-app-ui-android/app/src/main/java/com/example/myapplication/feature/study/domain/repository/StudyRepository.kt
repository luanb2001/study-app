package com.example.myapplication.feature.study.domain.repository

import com.example.myapplication.feature.study.domain.FlashcardRefreshChange
import com.example.myapplication.feature.study.domain.FlashcardReviewResult
import com.example.myapplication.feature.study.domain.FlashcardReviewState
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.StudyProgressSummary
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import java.time.LocalDate

/**
 * The app's single boundary for study data. Compose screens receive this contract
 * instead of depending on storage or HTTP details.
 *
 * Suspending writes are safe to invoke from the UI. The existing synchronous
 * operations are migrated as their screens are updated.
 */
interface StudyRepository {
    fun flashcards(): List<StoredFlashcard>

    suspend fun saveFlashcard(card: StoredFlashcard, creating: Boolean): Boolean

    suspend fun saveGeneratedFlashcards(cards: List<StoredFlashcard>): Boolean

    suspend fun deleteFlashcard(id: String): Boolean

    /** Saves the confirmed refresh of cards whose Notion page changed, all at once. */
    suspend fun applyFlashcardRefresh(changes: List<FlashcardRefreshChange>): Boolean = false

    suspend fun flashcardReviewState(subject: String): FlashcardReviewState

    /** The Notion pages linked to each subject, synchronized with the account. */
    fun subjectNotionSources(): List<SubjectNotionSource>

    /** Links one page to the subject. Returns false when it already has the most pages or the write failed. */
    suspend fun linkNotionPage(subject: String, connectionId: String, pageId: String, pageTitle: String): Boolean

    suspend fun unlinkNotionPage(id: String): Boolean

    /**
     * Remembers the pages of one account the user approved for the subject, by page ID and title, so later
     * reviews use them. Pages of other accounts stay linked.
     */
    suspend fun replaceNotionPages(subject: String, connectionId: String, pages: Map<String, String>): Boolean

    /**
     * Applies the session and records it as a study at most once. Returns null when the local write needs a
     * retry. An [extraPart], continued by choice after a review, keeps the size of the next review.
     */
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

    /** Saves the form at most once for the submitted ID. Returns false if the form needs a retry. */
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
