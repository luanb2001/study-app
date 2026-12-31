package com.example.myapplication.feature.study.data.local

import android.database.sqlite.SQLiteOpenHelper
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.FLASHCARD
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.SCHEDULED_STUDY
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.STUDY
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.UPSERT
import com.example.myapplication.feature.study.domain.model.stableReviewId
import com.example.myapplication.feature.study.domain.model.studySubjectKey

internal class AccountDataTables(
    private val sqLiteOpenHelper: SQLiteOpenHelper,
    private val syncTables: SyncTables,
    private val studyTables: StudyTables,
    private val notionSourceTable: NotionSourceTable,
    private val flashcardTables: FlashcardTables
) {
    fun deleteAccountData(accountId: String) = this.sqLiteOpenHelper.inTransaction {
        val db = this.sqLiteOpenHelper.writableDatabase
        val tables = listOf(
            "study_entries", "scheduled_studies", "review_schedules", "flashcards", "flashcard_ratings",
            "flashcard_review_settings", "subject_notion_sources", "pending_changes", "sync_entity_versions", "sync_state", "sync_conflicts", "sync_rejections"
        )

        tables.forEach { table -> db.delete(table, "account_id = ?", arrayOf(accountId)) }

    }

    fun claimDeviceData(installationId: String, accountId: String) {
        val db = this.sqLiteOpenHelper.writableDatabase
        db.beginTransaction()

        try {
            val scopes = arrayOf("", installationId)
            val studies = scopes.flatMap(this.studyTables::loadStudies).distinctBy { it.id }
            val schedules = scopes.flatMap(this.studyTables::loadScheduledStudies).distinctBy { it.id }
            val cards = scopes.flatMap(this.flashcardTables::loadFlashcards)
            val notionSources = scopes.flatMap(this.notionSourceTable::loadSubjectNotionSources)
            val reviews = scopes.flatMap(this.studyTables::loadReviews).distinctBy { studySubjectKey(it.subject) }
            val accountReviews = this.studyTables.loadReviews(accountId).associateBy { studySubjectKey(it.subject) }
            db.delete("pending_changes", "account_id IN (?, ?)", scopes)
            db.delete("sync_entity_versions", "account_id IN (?, ?)", scopes)
            db.delete("sync_state", "account_id IN (?, ?)", scopes)
            db.delete("sync_conflicts", "account_id IN (?, ?)", scopes)
            db.execSQL(
                "UPDATE study_entries SET account_id = ? WHERE account_id IN (?, ?)",
                arrayOf(accountId, *scopes)
            )
            db.execSQL(
                "UPDATE scheduled_studies SET account_id = ? WHERE account_id IN (?, ?)",
                arrayOf(accountId, *scopes)
            )

            db.execSQL("UPDATE flashcards SET account_id = ? WHERE account_id IN (?, ?)", arrayOf(accountId, *scopes))

            for (table in listOf("flashcard_ratings", "flashcard_review_settings")) {
                // An account used before on this device keeps its own progress.
                db.execSQL(
                    "UPDATE OR IGNORE $table SET account_id = ? WHERE account_id IN (?, ?)", arrayOf(accountId, *scopes)
                )
                db.delete(table, "account_id IN (?, ?)", scopes)
            }

            cards.forEach { this.syncTables.enqueueChange(accountId, FLASHCARD, it.id, UPSERT, it.toPayload()) }

            db.delete("subject_notion_sources", "account_id IN (?, ?)", scopes)

            for (source in notionSources) {
                this.notionSourceTable.writeNotionSource(accountId, source.subject, source.connectionId, source.pageId, source.pageTitle)
            }

            studies.forEach { this.syncTables.enqueueChange(accountId, STUDY, it.id, UPSERT, it.toPayload()) }

            schedules.forEach {
                this.syncTables.enqueueChange(accountId, SCHEDULED_STUDY, it.id, UPSERT, it.toPayload())
            }

            reviews.forEach { review ->
                val subjectKey = studySubjectKey(review.subject)
                val claimedReview = review.copy(
                    id = accountReviews[subjectKey]?.id ?: stableReviewId(accountId, review.subject)
                )
                db.delete("review_schedules", "account_id IN (?, ?) AND subject_key = ?", arrayOf(*scopes, subjectKey))
                upsertLocalEntity(db, "review_schedules", accountId, claimedReview.id, reviewValues(accountId, claimedReview))
                this.studyTables.enqueueReviewUpsert(accountId, claimedReview)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun assignLegacyTrialData(installationId: String) {
        val db = this.sqLiteOpenHelper.writableDatabase
        db.beginTransaction()

        try {
            db.execSQL("UPDATE flashcards SET account_id = ? WHERE account_id = ''", arrayOf(installationId))
            db.execSQL("UPDATE study_entries SET account_id = ? WHERE account_id = ''", arrayOf(installationId))
            db.execSQL(
                "UPDATE scheduled_studies SET account_id = ? WHERE account_id = ''",
                arrayOf(installationId)
            )
            db.execSQL(
                "UPDATE review_schedules SET account_id = ? WHERE account_id = ''",
                arrayOf(installationId)
            )
            db.execSQL("UPDATE pending_changes SET account_id = ? WHERE account_id = ''", arrayOf(installationId))
            db.execSQL(
                "UPDATE sync_entity_versions SET account_id = ? WHERE account_id = ''",
                arrayOf(installationId)
            )
            db.execSQL("UPDATE sync_state SET account_id = ? WHERE account_id = ''", arrayOf(installationId))
            db.execSQL(
                "UPDATE sync_conflicts SET account_id = ? WHERE account_id = ''",
                arrayOf(installationId)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
