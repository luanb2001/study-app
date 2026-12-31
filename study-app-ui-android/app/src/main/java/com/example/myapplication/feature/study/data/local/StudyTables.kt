package com.example.myapplication.feature.study.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteOpenHelper
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.DELETE
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.REVIEW
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.SCHEDULED_STUDY
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.STUDY
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.UPSERT
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.stableReviewId
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import java.time.LocalDate

internal class StudyTables(
    private val sqLiteOpenHelper: SQLiteOpenHelper,
    private val syncTables: SyncTables
) {
    fun loadStudies(accountId: String): List<StudyEntry> =
        this.sqLiteOpenHelper.readableDatabase.rawQuery(
            """
                SELECT id, study_date, subject, description, duration_minutes, session_count
                FROM study_entries WHERE account_id = ? ORDER BY study_date DESC, rowid DESC
            """.trimIndent(),
            arrayOf(accountId)
        ).use { cursor ->
            buildList {

                while (cursor.moveToNext()) {
                    add(
                        StudyEntry(
                            date = LocalDate.parse(cursor.getString(1)),
                            subject = cursor.getString(2),
                            description = cursor.getString(3),
                            durationMinutes = cursor.getInt(4),
                            sessionCount = cursor.getInt(5),
                            id = cursor.getString(0)
                        )
                    )
                }

            }
        }

    fun replaceStudies(accountId: String, studies: List<StudyEntry>) {
        val db = this.sqLiteOpenHelper.writableDatabase
        db.beginTransaction()

        try {

            studies.forEach { study ->
                upsertLocalEntity(db, "study_entries", accountId, study.id, studyValues(accountId, study))
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun recordStudyAndEnqueue(accountId: String, study: StudyEntry, review: ReviewSchedule) {
        this.sqLiteOpenHelper.inTransaction {
            this.writeStudyAndReview(accountId, study, review)
        }
    }

    fun recordStudyOnceAndEnqueue(
        accountId: String,
        study: StudyEntry,
        isReview: Boolean,
        scheduledStudyId: String
    ): Boolean =
        this.sqLiteOpenHelper.inTransaction {

            if (this.syncTables.alreadySubmitted("study_entries", STUDY, accountId, study.id)) return@inTransaction false

            val existingReview = this.sqLiteOpenHelper.writableDatabase.rawQuery(
                "SELECT id, subject, due_date, interval_index FROM review_schedules WHERE account_id = ? AND subject_key = ?",
                arrayOf(accountId, studySubjectKey(study.subject))
            ).use { if (it.moveToFirst()) it.toReviewSchedule() else null }
            val review = createNextReviewSchedule(study, existingReview, isReview, stableReviewId(accountId, study.subject))
            this.writeStudyAndReview(accountId, study, review)

            if (scheduledStudyId.isNotEmpty() && this.deleteScheduledStudy(accountId, scheduledStudyId) > 0) {
                this.enqueueScheduledStudyDelete(accountId, scheduledStudyId)
            }

            true
        }

    fun writeStudyAndReview(accountId: String, study: StudyEntry, review: ReviewSchedule) {
        this.writeStudy(accountId, study)
        this.saveReviewAndEnqueue(accountId, review)
    }

    fun writeStudy(accountId: String, study: StudyEntry) {
        upsertLocalEntity(
            this.sqLiteOpenHelper.writableDatabase, "study_entries", accountId, study.id, studyValues(accountId, study)
        )
        this.enqueueStudyUpsert(accountId, study)
    }

    fun saveReviewAndEnqueue(accountId: String, review: ReviewSchedule) {
        this.sqLiteOpenHelper.inTransaction {
            upsertLocalEntity(
                this.sqLiteOpenHelper.writableDatabase, "review_schedules", accountId, review.id, reviewValues(accountId, review)
            )
            this.enqueueReviewUpsert(accountId, review)
        }
    }

    fun scheduleStudyAndEnqueue(accountId: String, study: ScheduledStudy): Boolean =
        this.sqLiteOpenHelper.inTransaction {

            if (this.syncTables.alreadySubmitted("scheduled_studies", SCHEDULED_STUDY, accountId, study.id)) {
                return@inTransaction false
            }

            this.sqLiteOpenHelper.writableDatabase.insertOrThrow("scheduled_studies", null, scheduledValues(accountId, study))
            this.enqueueScheduledStudyUpsert(accountId, study)
            true
        }

    fun rescheduleReviewAndEnqueue(accountId: String, reviewId: String, newDate: LocalDate): Boolean =
        this.sqLiteOpenHelper.inTransaction {
            val current = this.sqLiteOpenHelper.writableDatabase.rawQuery(
                "SELECT subject, due_date, interval_index FROM review_schedules WHERE account_id = ? AND id = ?",
                arrayOf(accountId, reviewId)
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    ReviewSchedule(
                        cursor.getString(0), LocalDate.parse(cursor.getString(1)), cursor.getInt(2), reviewId
                    )
                } else {
                    null
                }
            }

            if (current == null || current.dueDate == newDate) return@inTransaction false

            this.sqLiteOpenHelper.writableDatabase.update(
                "review_schedules",
                ContentValues().apply { put("due_date", newDate.toString()) },
                "account_id = ? AND id = ?",
                arrayOf(accountId, reviewId)
            )
            this.enqueueReviewUpsert(accountId, current.copy(dueDate = newDate))
            true
        }

    fun deleteStudyAndReviewIfLast(accountId: String, studyId: String): Boolean =
        this.sqLiteOpenHelper.inTransaction {
            val db = this.sqLiteOpenHelper.writableDatabase
            val subject = db.rawQuery(
                "SELECT subject FROM study_entries WHERE account_id = ? AND id = ?",
                arrayOf(accountId, studyId)
            ).use { if (it.moveToFirst()) it.getString(0) else null }
                ?: return@inTransaction false

            this.deleteStudy(accountId, studyId)
            this.enqueueStudyDelete(accountId, studyId)

            val key = studySubjectKey(subject)
            val hasOtherStudies = db.rawQuery(
                "SELECT subject FROM study_entries WHERE account_id = ?",
                arrayOf(accountId)
            ).use { cursor ->
                generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }
                    .any { studySubjectKey(it) == key }
            }

            if (!hasOtherStudies) {
                val reviewId = db.rawQuery(
                    "SELECT id FROM review_schedules WHERE account_id = ? AND subject_key = ?",
                    arrayOf(accountId, key)
                ).use { if (it.moveToFirst()) it.getString(0) else null }

                if (reviewId != null) {
                    this.deleteReviews(accountId, listOf(reviewId))
                    this.enqueueReviewDelete(accountId, reviewId)
                }

            }

            true
        }

    fun deleteStudyAndEnqueue(accountId: String, studyId: String, reviewIds: List<String>) {
        this.sqLiteOpenHelper.inTransaction {
            this.deleteStudy(accountId, studyId)
            this.enqueueStudyDelete(accountId, studyId)
            this.deleteReviews(accountId, reviewIds)

            reviewIds.forEach { reviewId ->
                this.enqueueReviewDelete(accountId, reviewId)
            }

        }
    }

    fun cancelScheduledStudyAndEnqueue(accountId: String, studyId: String): Boolean =
        this.sqLiteOpenHelper.inTransaction {

            if (this.deleteScheduledStudy(accountId, studyId) == 0) return@inTransaction false

            this.enqueueScheduledStudyDelete(accountId, studyId)
            true
        }

    fun enqueueStudyUpsert(accountId: String, study: StudyEntry) {
        this.syncTables.enqueueChange(accountId, STUDY, study.id, UPSERT, study.toPayload())
    }

    fun enqueueStudyDelete(accountId: String, studyId: String) {
        this.syncTables.enqueueChange(accountId, STUDY, studyId, DELETE, null)
    }

    fun deleteStudy(accountId: String, studyId: String) {
        this.sqLiteOpenHelper.writableDatabase.delete(
            "study_entries",
            "account_id = ? AND id = ?",
            arrayOf(accountId, studyId)
        )
    }

    fun loadScheduledStudies(accountId: String): List<ScheduledStudy> =
        this.sqLiteOpenHelper.readableDatabase.rawQuery(
            """
                SELECT id, study_date, subject, session_count, study_minutes, break_minutes
                FROM scheduled_studies WHERE account_id = ? ORDER BY study_date, subject
            """.trimIndent(),
            arrayOf(accountId)
        ).use { cursor ->
            buildList {

                while (cursor.moveToNext()) {
                    add(
                        ScheduledStudy(
                            date = LocalDate.parse(cursor.getString(1)),
                            subject = cursor.getString(2),
                            sessionCount = cursor.getInt(3),
                            studyMinutes = cursor.getInt(4),
                            breakMinutes = cursor.getInt(5),
                            id = cursor.getString(0)
                        )
                    )
                }

            }
        }

    fun replaceScheduledStudies(accountId: String, studies: List<ScheduledStudy>) {
        val db = this.sqLiteOpenHelper.writableDatabase
        db.beginTransaction()

        try {

            studies.forEach { study ->
                upsertLocalEntity(db, "scheduled_studies", accountId, study.id, scheduledValues(accountId, study))
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun enqueueScheduledStudyUpsert(accountId: String, study: ScheduledStudy) {
        this.syncTables.enqueueChange(accountId, SCHEDULED_STUDY, study.id, UPSERT, study.toPayload())
    }

    fun enqueueScheduledStudyDelete(accountId: String, studyId: String) {
        this.syncTables.enqueueChange(accountId, SCHEDULED_STUDY, studyId, DELETE, null)
    }

    fun deleteScheduledStudy(accountId: String, studyId: String): Int =
        this.sqLiteOpenHelper.writableDatabase.delete(
            "scheduled_studies",
            "account_id = ? AND id = ?",
            arrayOf(accountId, studyId)
        )

    fun loadReviews(accountId: String): List<ReviewSchedule> =
        this.sqLiteOpenHelper.readableDatabase.rawQuery(
            """
                SELECT id, subject, due_date, interval_index
                FROM review_schedules WHERE account_id = ? ORDER BY due_date
            """.trimIndent(),
            arrayOf(accountId)
        ).use { cursor ->
            buildList {

                while (cursor.moveToNext()) {
                    add(cursor.toReviewSchedule())
                }

            }
        }

    fun replaceReviews(accountId: String, reviews: List<ReviewSchedule>) {
        val db = this.sqLiteOpenHelper.writableDatabase
        db.beginTransaction()

        try {

            reviews.forEach { review ->
                upsertLocalEntity(db, "review_schedules", accountId, review.id, reviewValues(accountId, review))
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun enqueueReviewUpsert(accountId: String, review: ReviewSchedule) {
        this.syncTables.enqueueChange(accountId, REVIEW, review.id, UPSERT, review.toPayload())
    }

    fun enqueueReviewDelete(accountId: String, reviewId: String) {
        this.syncTables.enqueueChange(accountId, REVIEW, reviewId, DELETE, null)
    }

    fun deleteReviews(accountId: String, reviewIds: List<String>) {
        reviewIds.forEach { reviewId ->
            this.sqLiteOpenHelper.writableDatabase.delete(
                "review_schedules",
                "account_id = ? AND id = ?",
                arrayOf(accountId, reviewId)
            )
        }
    }
}
