package com.example.myapplication.feature.study.data.local

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.Snapshot
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.domain.FlashcardRefreshChange
import com.example.myapplication.feature.study.domain.FlashcardReviewResult
import com.example.myapplication.feature.study.domain.FlashcardReviewState
import com.example.myapplication.feature.study.domain.SpacedRepetitionSchedule
import com.example.myapplication.feature.study.domain.StudyProgressCalculator
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.StudyProgressSummary
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.domain.model.isValidStudyDescription
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import com.example.myapplication.feature.study.domain.model.stableReviewId
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalStudyRepository(
    private val context: Context,
    private val studyDataStore: LocalStudyDataStore = LocalStudyDataStore(context.applicationContext),
    private val reviewScheduleStore: ReviewScheduleStore =
        ReviewScheduleStore(context.applicationContext),
    private val authenticatedAccountId: String? = AccountSessionStore(context).load()?.accountId,
    private val accountId: String = authenticatedAccountId ?: DeviceIdentityStore(context).installationId()
) : StudyRepository {
    private val accountSessionStore = AccountSessionStore(context)
    private val cards = mutableStateListOf(*this.studyDataStore.flashcards().toTypedArray())
    private val notionSources = mutableStateListOf(*this.studyDataStore.subjectNotionSources().toTypedArray())

    override fun flashcards(): List<StoredFlashcard> = this.cards.toList()

    override suspend fun saveFlashcard(card: StoredFlashcard, creating: Boolean) = this.saveLocalChange {
        this.studyDataStore.saveFlashcard(card, creating)
    }

    override suspend fun saveGeneratedFlashcards(cards: List<StoredFlashcard>) = this.saveLocalChange {
        this.studyDataStore.saveGeneratedFlashcards(cards)
    }

    override suspend fun deleteFlashcard(id: String) = this.saveLocalChange {
        this.studyDataStore.deleteFlashcard(id)
    }

    override suspend fun applyFlashcardRefresh(changes: List<FlashcardRefreshChange>) = this.saveLocalChange {
        this.studyDataStore.applyFlashcardRefresh(changes)
    }

    override suspend fun flashcardReviewState(subject: String): FlashcardReviewState = withContext(Dispatchers.IO) {
        this@LocalStudyRepository.studyDataStore.flashcardReviewState(subject)
    }

    override fun subjectNotionSources(): List<SubjectNotionSource> = this.notionSources.toList()

    override suspend fun linkNotionPage(
        subject: String, connectionId: String, pageId: String, pageTitle: String
    ): Boolean {
        var linked = false
        val saved = this.saveLocalChange {
            linked = this.studyDataStore.linkNotionPage(subject, connectionId, pageId, pageTitle)
            linked
        }
        return saved && linked
    }

    override suspend fun unlinkNotionPage(id: String): Boolean = this.saveLocalChange {
        this.studyDataStore.unlinkNotionPage(id)
    }

    override suspend fun replaceNotionPages(
        subject: String, connectionId: String, pages: Map<String, String>
    ): Boolean {
        var replaced = false
        val saved = this.saveLocalChange {
            replaced = this.studyDataStore.replaceNotionPages(subject, connectionId, pages)
            replaced
        }
        return saved && replaced
    }

    override suspend fun completeFlashcardReview(
        sessionId: String, subject: String, ratings: Map<String, ReviewDifficulty>, durationMinutes: Int,
        extraPart: Boolean
    ): FlashcardReviewResult? {
        var result: FlashcardReviewResult? = null
        val saved = this.saveLocalChange {
            result = this.studyDataStore.completeFlashcardReview(sessionId, subject, ratings, durationMinutes, extraPart)
            true
        }
        return result.takeIf { saved }
    }

    private val studyEntries = mutableStateListOf(*this@LocalStudyRepository.studyDataStore.loadStudies().toTypedArray())
    private val scheduledStudies =
        mutableStateListOf(*this@LocalStudyRepository.studyDataStore.loadScheduledStudies().toTypedArray())
    private val reviewSchedules = mutableStateListOf<ReviewSchedule>().apply {
        addAll(this@LocalStudyRepository.reviewScheduleStore.load())
    }

    private val pendingChanges = mutableIntStateOf(this@LocalStudyRepository.studyDataStore.pendingChangeCount())

    val pendingChangeCount: Int
        get() = this.pendingChanges.intValue

    override fun all(): List<StudyEntry> = this.studyEntries.toList()

    override fun scheduled(): List<ScheduledStudy> = this.scheduledStudies.toList()

    override fun dueReviews(today: LocalDate): List<ReviewSchedule> =
        this@LocalStudyRepository.reviewSchedules()
            .filter { !it.dueDate.isAfter(today) }
            .sortedBy { it.dueDate }

    override fun reviewSchedules(): List<ReviewSchedule> = this.reviewSchedules.sortedBy { it.dueDate }

    override fun progressSummary(): StudyProgressSummary = this.calculateProgressSummary()

    override fun forSubject(subject: String): List<StudyEntry> {
        val key = studySubjectKey(subject)
        return this.studyEntries.filter { studySubjectKey(it.subject) == key }
    }

    override fun recordStudy(entry: StudyEntry, isReview: Boolean) {
        this.accountSessionStore.ifAccountAvailable(this.accountId) {
            this.validateStudy(entry)
            this.studyDataStore.recordStudy(entry, this.nextReviewSchedule(entry, isReview))
        } ?: return
        this.refreshFromDatabase()
        this.scheduleSynchronization()
    }

    override suspend fun recordManualStudy(entry: StudyEntry): Boolean = this.saveLocalChange {
        this.writeStudyOnce(entry, isReview = false, scheduledStudyId = "")
    }

    override suspend fun completePomodoro(entry: StudyEntry, isReview: Boolean, scheduledStudyId: String): Boolean =
        this.saveLocalChange { this.writeStudyOnce(entry, isReview, scheduledStudyId) }

    private fun writeStudyOnce(entry: StudyEntry, isReview: Boolean, scheduledStudyId: String): Boolean {
        this.validateStudy(entry)
        return this.studyDataStore.recordStudyOnce(entry, isReview, scheduledStudyId)
    }

    private fun validateStudy(entry: StudyEntry) {
        require(isValidStudySubject(entry.subject))
        require(isValidStudyDescription(entry.description))
        require(entry.durationMinutes in 1..MAX_TIMER_MINUTES && entry.sessionCount > 0)
        require(!entry.date.isAfter(LocalDate.now()))
    }

    private fun nextReviewSchedule(entry: StudyEntry, isReview: Boolean): ReviewSchedule {
        val existingSchedule = this.reviewForSubject(entry.subject)
        return createNextReviewSchedule(
            entry,
            existingSchedule,
            isReview,
            stableReviewId(this@LocalStudyRepository.accountId, entry.subject)
        )
    }

    override fun completeFlashcardReview(subject: String, difficulty: ReviewDifficulty): ReviewSchedule {
        val existingSchedule = this.reviewForSubject(subject)
        val currentIntervalIndex = existingSchedule?.intervalIndex ?: 0
        val nextIntervalIndex = SpacedRepetitionSchedule.intervalIndexAfterReview(
            currentIntervalIndex,
            difficulty
        )
        val nextSchedule = ReviewSchedule(
            subject = existingSchedule?.subject ?: subject,
            dueDate = SpacedRepetitionSchedule.dueDate(
                LocalDate.now(),
                nextIntervalIndex
            ),
            intervalIndex = nextIntervalIndex,
            id = existingSchedule?.id ?: stableReviewId(this@LocalStudyRepository.accountId, subject)
        )
        this.accountSessionStore.ifAccountAvailable(this.accountId) {
            this.studyDataStore.saveReview(nextSchedule)
        } ?: return nextSchedule
        this.refreshFromDatabase()
        this.scheduleSynchronization()
        return nextSchedule
    }

    override suspend fun schedule(study: ScheduledStudy): Boolean = this.saveLocalChange {
        require(isValidStudySubject(study.subject))
        require(study.studyMinutes in 1..MAX_TIMER_MINUTES && study.breakMinutes in 1..MAX_TIMER_MINUTES)
        require(study.sessionCount > 0 && !study.date.isBefore(LocalDate.now()))
        this.studyDataStore.scheduleStudy(study)
    }

    override suspend fun rescheduleReview(reviewId: String, newDate: LocalDate): Boolean =
        this.saveLocalChange {
            this.studyDataStore.rescheduleReview(reviewId, newDate)
        }

    override suspend fun deleteStudy(studyId: String): Boolean = this.saveLocalChange {
        this.studyDataStore.deleteStudyAndReviewIfLast(studyId)
    }

    override suspend fun cancelScheduledStudy(studyId: String): Boolean = this.saveLocalChange {
        this.studyDataStore.cancelScheduledStudy(studyId)
    }

    private suspend fun saveLocalChange(write: () -> Boolean): Boolean = withContext(Dispatchers.IO) {
        try {
            val changed = this@LocalStudyRepository.accountSessionStore.ifAccountAvailable(
                this@LocalStudyRepository.accountId, write
            ) ?: return@withContext false
            this@LocalStudyRepository.refreshAfterWrite(changed)
            true
        } catch (_: SQLiteException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun refreshAfterWrite(changed: Boolean) {

        if (changed) this.scheduleSynchronization()

        this.refreshFromDatabase()

    }

    @Synchronized
    fun refreshFromDatabase() {
        val cards = this.studyDataStore.flashcards()
        val notionSources = this.studyDataStore.subjectNotionSources()
        val studies = this.studyDataStore.loadStudies()
        val scheduled = this.studyDataStore.loadScheduledStudies()
        val reviews = this.reviewScheduleStore.load()
        val pending = this.studyDataStore.pendingChangeCount()
        Snapshot.withMutableSnapshot {
            this.cards.clear()
            this.cards.addAll(cards)
            this.notionSources.clear()
            this.notionSources.addAll(notionSources)
            this.pendingChanges.intValue = pending
            this.studyEntries.clear()
            this.studyEntries.addAll(studies)
            this.scheduledStudies.clear()
            this.scheduledStudies.addAll(scheduled)
            this.reviewSchedules.clear()
            this.reviewSchedules.addAll(reviews)
        }
    }

    private fun scheduleSynchronization() {

        if (this@LocalStudyRepository.authenticatedAccountId != null) {
            StudySyncWorker.enqueue(this@LocalStudyRepository.context, this@LocalStudyRepository.accountId)
        }

    }

    private fun calculateProgressSummary(): StudyProgressSummary {
        val today = LocalDate.now()
        val studies = this.all()
        val studyDates = studies.map { it.date }.toSet()
        val streakDays = StudyProgressCalculator.currentStreakDays(studyDates, today)
        val monthlyStudyHours = studies
            .filter { it.date.year == today.year && it.date.month == today.month }
            .sumOf { it.durationMinutes } / MINUTES_PER_HOUR
        val subjectCount = studies
            .map { studySubjectKey(it.subject) }
            .distinct()
            .size

        return StudyProgressSummary(
            streakDays = streakDays,
            monthlyStudyHours = monthlyStudyHours,
            subjectCount = subjectCount
        )
    }

    private fun reviewForSubject(subject: String): ReviewSchedule? {
        val key = studySubjectKey(subject)
        return this.reviewSchedules.firstOrNull { studySubjectKey(it.subject) == key }
    }

    private companion object {
        const val MINUTES_PER_HOUR = 60
    }
}

internal fun createNextReviewSchedule(
    entry: StudyEntry,
    existingSchedule: ReviewSchedule?,
    isReview: Boolean,
    newReviewId: String
): ReviewSchedule {
    val nextIntervalIndex = if (isReview && existingSchedule != null) {
        SpacedRepetitionSchedule.nextIntervalIndex(existingSchedule.intervalIndex)
    } else {
        0
    }
    return ReviewSchedule(
        subject = existingSchedule?.subject ?: entry.subject,
        dueDate = if (nextIntervalIndex == 0) {
            SpacedRepetitionSchedule.firstReviewDueDate(entry.date)
        } else {
            SpacedRepetitionSchedule.dueDate(entry.date, nextIntervalIndex)
        },
        intervalIndex = nextIntervalIndex,
        id = existingSchedule?.id ?: newReviewId
    )
}
