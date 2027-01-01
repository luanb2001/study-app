package com.example.myapplication.feature.study.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.myapplication.feature.study.data.sync.AcceptedSyncChange
import com.example.myapplication.feature.study.data.sync.DownloadedSyncChange
import com.example.myapplication.feature.study.data.sync.PendingSyncChange
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.data.sync.RejectedSyncChange
import com.example.myapplication.feature.study.data.sync.SyncRejection
import com.example.myapplication.feature.study.domain.FlashcardRefreshChange
import com.example.myapplication.feature.study.domain.FlashcardReviewResult
import com.example.myapplication.feature.study.domain.FlashcardReviewState
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import java.time.LocalDate
import org.json.JSONObject

class StudyDatabase internal constructor(context: Context, databaseName: String) : SQLiteOpenHelper(
    context.applicationContext,
    databaseName,
    null,
    DATABASE_VERSION
) {
    constructor(context: Context) : this(context, DATABASE_NAME)

    private val syncTables = SyncTables(this)
    private val studyTables = StudyTables(this, this.syncTables)
    private val notionSourceTable = NotionSourceTable(this, this.syncTables)
    private val flashcardTables =
        FlashcardTables(this, this.syncTables, this.studyTables, this.notionSourceTable)
    private val accountDataTables =
        AccountDataTables(this, this.syncTables, this.studyTables, this.notionSourceTable, this.flashcardTables)

    init {
        super.writableDatabase
        LegacyPreferencesMigration(context.applicationContext, this).migrate()
    }

    override fun onCreate(db: SQLiteDatabase) = StudyDatabaseSchema.create(db)

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        StudyDatabaseSchema.upgrade(db, oldVersion)

    fun loadFlashcardReviewState(accountId: String, subject: String): FlashcardReviewState =
        this.flashcardTables.loadFlashcardReviewState(accountId, subject)

    fun loadSubjectNotionSources(accountId: String): List<SubjectNotionSource> =
        this.notionSourceTable.loadSubjectNotionSources(accountId)

    fun linkNotionPage(
        accountId: String, subject: String, connectionId: String, pageId: String, pageTitle: String
    ): Boolean =
        this.notionSourceTable.linkNotionPage(accountId, subject, connectionId, pageId, pageTitle)

    fun unlinkNotionPage(accountId: String, id: String): Boolean =
        this.notionSourceTable.unlinkNotionPage(accountId, id)

    fun replaceNotionPages(
        accountId: String, subject: String, connectionId: String, pages: Map<String, String>
    ): Boolean =
        this.notionSourceTable.replaceNotionPages(accountId, subject, connectionId, pages)

    fun completeFlashcardReviewAndEnqueue(
        accountId: String, sessionId: String, subject: String, ratings: Map<String, ReviewDifficulty>,
        durationMinutes: Int, extraPart: Boolean = false
    ): FlashcardReviewResult =
        this.flashcardTables.completeFlashcardReviewAndEnqueue(
            accountId, sessionId, subject, ratings, durationMinutes, extraPart
        )

    fun loadFlashcards(accountId: String): List<StoredFlashcard> =
        this.flashcardTables.loadFlashcards(accountId)

    fun saveFlashcard(accountId: String, card: StoredFlashcard, creating: Boolean): Boolean =
        this.flashcardTables.saveFlashcard(accountId, card, creating)

    fun saveGeneratedFlashcards(accountId: String, cards: List<StoredFlashcard>): Boolean =
        this.flashcardTables.saveGeneratedFlashcards(accountId, cards)

    fun applyFlashcardRefresh(accountId: String, changes: List<FlashcardRefreshChange>): Boolean =
        this.flashcardTables.applyFlashcardRefresh(accountId, changes)

    fun deleteFlashcard(accountId: String, id: String): Boolean =
        this.flashcardTables.deleteFlashcard(accountId, id)

    fun loadStudies(accountId: String): List<StudyEntry> =
        this.studyTables.loadStudies(accountId)

    fun replaceStudies(accountId: String, studies: List<StudyEntry>) =
        this.studyTables.replaceStudies(accountId, studies)

    fun recordStudyAndEnqueue(accountId: String, study: StudyEntry, review: ReviewSchedule) =
        this.studyTables.recordStudyAndEnqueue(accountId, study, review)

    fun recordStudyOnceAndEnqueue(
        accountId: String, study: StudyEntry, isReview: Boolean, scheduledStudyId: String
    ): Boolean =
        this.studyTables.recordStudyOnceAndEnqueue(accountId, study, isReview, scheduledStudyId)

    fun saveReviewAndEnqueue(accountId: String, review: ReviewSchedule) =
        this.studyTables.saveReviewAndEnqueue(accountId, review)

    fun scheduleStudyAndEnqueue(accountId: String, study: ScheduledStudy): Boolean =
        this.studyTables.scheduleStudyAndEnqueue(accountId, study)

    fun rescheduleReviewAndEnqueue(accountId: String, reviewId: String, newDate: LocalDate): Boolean =
        this.studyTables.rescheduleReviewAndEnqueue(accountId, reviewId, newDate)

    fun deleteStudyAndReviewIfLast(accountId: String, studyId: String): Boolean =
        this.studyTables.deleteStudyAndReviewIfLast(accountId, studyId)

    fun deleteStudyAndEnqueue(accountId: String, studyId: String, reviewIds: List<String>) =
        this.studyTables.deleteStudyAndEnqueue(accountId, studyId, reviewIds)

    fun cancelScheduledStudyAndEnqueue(accountId: String, studyId: String): Boolean =
        this.studyTables.cancelScheduledStudyAndEnqueue(accountId, studyId)

    fun enqueueStudyUpsert(accountId: String, study: StudyEntry) =
        this.studyTables.enqueueStudyUpsert(accountId, study)

    fun deleteStudy(accountId: String, studyId: String) =
        this.studyTables.deleteStudy(accountId, studyId)

    fun loadScheduledStudies(accountId: String): List<ScheduledStudy> =
        this.studyTables.loadScheduledStudies(accountId)

    fun replaceScheduledStudies(accountId: String, studies: List<ScheduledStudy>) =
        this.studyTables.replaceScheduledStudies(accountId, studies)

    fun enqueueScheduledStudyUpsert(accountId: String, study: ScheduledStudy) =
        this.studyTables.enqueueScheduledStudyUpsert(accountId, study)

    fun loadReviews(accountId: String): List<ReviewSchedule> =
        this.studyTables.loadReviews(accountId)

    fun replaceReviews(accountId: String, reviews: List<ReviewSchedule>) =
        this.studyTables.replaceReviews(accountId, reviews)

    fun enqueueReviewUpsert(accountId: String, review: ReviewSchedule) =
        this.studyTables.enqueueReviewUpsert(accountId, review)

    fun pendingChangeCount(accountId: String): Int =
        this.syncTables.pendingChangeCount(accountId)

    fun pendingChanges(accountId: String, limit: Int): List<PendingSyncChange> =
        this.syncTables.pendingChanges(accountId, limit)

    fun rejectPendingChange(accountId: String, changeId: String, rejection: SyncRejection) =
        this.syncTables.rejectPendingChange(accountId, changeId, rejection)

    fun rejectedChange(accountId: String): RejectedSyncChange? =
        this.syncTables.rejectedChange(accountId)

    fun resolveRejectedChange(accountId: String, changeId: String, correctedPayload: JSONObject?): Boolean =
        this.syncTables.resolveRejectedChange(accountId, changeId, correctedPayload)

    fun syncCursor(accountId: String): Long =
        this.syncTables.syncCursor(accountId)

    fun applySyncPage(
        accountId: String, accepted: List<AcceptedSyncChange>, changes: List<DownloadedSyncChange>, cursor: Long
    ) =
        this.syncTables.applySyncPage(accountId, accepted, changes, cursor)

    fun markAccepted(accountId: String, accepted: List<AcceptedSyncChange>) =
        this.syncTables.markAccepted(accountId, accepted)

    fun applyServerChanges(accountId: String, changes: List<DownloadedSyncChange>) =
        this.syncTables.applyServerChanges(accountId, changes)

    fun saveSyncCursor(accountId: String, cursor: Long) =
        this.syncTables.saveSyncCursor(accountId, cursor)

    fun recordConflict(accountId: String, conflict: PendingSyncConflict) =
        this.syncTables.recordConflict(accountId, conflict)

    fun pendingConflicts(accountId: String): List<PendingSyncConflict> =
        this.syncTables.pendingConflicts(accountId)

    fun resolveConflict(accountId: String, conflict: PendingSyncConflict, keepServer: Boolean): Boolean =
        this.syncTables.resolveConflict(accountId, conflict, keepServer)

    internal fun deleteAccountData(accountId: String) =
        this.accountDataTables.deleteAccountData(accountId)

    fun claimDeviceData(installationId: String, accountId: String) =
        this.accountDataTables.claimDeviceData(installationId, accountId)

    fun assignLegacyTrialData(installationId: String) =
        this.accountDataTables.assignLegacyTrialData(installationId)

    companion object {
        private var sharedInstance: StudyDatabase? = null

        /**
         * Never close this connection: a write can still be running when a screen leaves. Short jobs open their own
         * instance with `use`.
         */
        @Synchronized
        fun shared(context: Context): StudyDatabase =
            this.sharedInstance ?: StudyDatabase(context).also { this.sharedInstance = it }

        const val STUDY = "STUDY"
        const val SCHEDULED_STUDY = "SCHEDULED_STUDY"
        const val FLASHCARD = "FLASHCARD"
        const val REVIEW = "REVIEW"
        const val SUBJECT_NOTION_SOURCE = "SUBJECT_NOTION_SOURCE"
        const val UPSERT = "UPSERT"
        const val DELETE = "DELETE"
        private const val DATABASE_NAME = "study_app.db"
        private const val DATABASE_VERSION = 11
    }
}
