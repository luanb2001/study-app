package com.example.myapplication.feature.study.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteOpenHelper
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.DELETE
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.FLASHCARD
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.UPSERT
import com.example.myapplication.feature.study.domain.FlashcardRating
import com.example.myapplication.feature.study.domain.FlashcardRefreshChange
import com.example.myapplication.feature.study.domain.FlashcardReviewPlanner
import com.example.myapplication.feature.study.domain.FlashcardReviewResult
import com.example.myapplication.feature.study.domain.FlashcardReviewSettings
import com.example.myapplication.feature.study.domain.FlashcardReviewState
import com.example.myapplication.feature.study.domain.SpacedRepetitionSchedule
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.stableReviewId
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray

internal class FlashcardTables(
    private val sqLiteOpenHelper: SQLiteOpenHelper,
    private val syncTables: SyncTables,
    private val studyTables: StudyTables,
    private val notionSourceTable: NotionSourceTable
) {
    fun loadFlashcardReviewState(accountId: String, subject: String): FlashcardReviewState = this.sqLiteOpenHelper.inTransaction {
        val subjectKey = studySubjectKey(subject)
        FlashcardReviewState(
            cards = this.loadFlashcards(accountId).filter { studySubjectKey(it.subject) == subjectKey },
            ratings = this.loadFlashcardRatings(accountId),
            settings = this.loadFlashcardReviewSettings(accountId, subjectKey).first,
            notionSources = this.notionSourceTable.loadSubjectNotionSources(accountId).filter { studySubjectKey(it.subject) == subjectKey }
        )
    }

    private fun loadFlashcardRatings(accountId: String): Map<String, FlashcardRating> =
        this.sqLiteOpenHelper.readableDatabase.rawQuery(
            "SELECT card_id, difficulty, reviewed_at FROM flashcard_ratings WHERE account_id = ?", arrayOf(accountId)
        ).use { cursor ->
            buildMap {

                while (cursor.moveToNext()) {
                    put(
                        cursor.getString(0),
                        FlashcardRating(ReviewDifficulty.valueOf(cursor.getString(1)), cursor.getLong(2))
                    )
                }

            }
        }

    private fun loadFlashcardReviewSettings(
        accountId: String, subjectKey: String
    ): Pair<FlashcardReviewSettings, String?> = this.sqLiteOpenHelper.readableDatabase.rawQuery(
        """
            SELECT card_count, notion_connection_id, notion_page_ids, last_session_id
            FROM flashcard_review_settings WHERE account_id = ? AND subject_key = ?
        """.trimIndent(),
        arrayOf(accountId, subjectKey)
    ).use { cursor ->
        if (cursor.moveToFirst()) {
            FlashcardReviewSettings(cursor.getInt(0)) to cursor.getString(3)
        } else {
            FlashcardReviewSettings() to null
        }
    }

    private fun saveFlashcardReviewSettings(
        accountId: String, subjectKey: String, settings: FlashcardReviewSettings, lastSessionId: String?
    ) {
        val values = ContentValues().apply {
            put("account_id", accountId)
            put("subject_key", subjectKey)
            put("card_count", settings.cardCount)
            // The pages moved to subject_notion_sources in version 9.
            putNull("notion_connection_id")
            put("notion_page_ids", "[]")
            put("last_session_id", lastSessionId)
        }
        this.sqLiteOpenHelper.writableDatabase.replaceOrThrow("flashcard_review_settings", null, values)
    }

    /**
     * Idempotent: repeating a [sessionId] returns the result already saved. An [extraPart] must not change the size
     * of the next review.
     */
    fun completeFlashcardReviewAndEnqueue(
        accountId: String, sessionId: String, subject: String, ratings: Map<String, ReviewDifficulty>,
        durationMinutes: Int, extraPart: Boolean = false
    ): FlashcardReviewResult = this.sqLiteOpenHelper.inTransaction {
        val subjectKey = studySubjectKey(subject)
        val (settings, lastSessionId) = this.loadFlashcardReviewSettings(accountId, subjectKey)
        val review = this.studyTables.loadReviews(accountId).firstOrNull { studySubjectKey(it.subject) == subjectKey }

        if (lastSessionId == sessionId && review != null) {
            return@inTransaction FlashcardReviewResult(review, settings.cardCount)
        }

        val reviewedAt = System.currentTimeMillis()

        ratings.forEach { (cardId, difficulty) ->
            val values = ContentValues().apply {
                put("account_id", accountId)
                put("card_id", cardId)
                put("difficulty", difficulty.name)
                put("reviewed_at", reviewedAt)
            }
            this.sqLiteOpenHelper.writableDatabase.replaceOrThrow("flashcard_ratings", null, values)
        }

        // The first study of a subject is reviewed the next day, as after a Pomodoro, however well it went.
        val interval = if (review == null) 0 else SpacedRepetitionSchedule.intervalIndexAfterReview(
            review.intervalIndex, FlashcardReviewPlanner.outcome(ratings.values)
        )
        val today = LocalDate.now()

        // Practice before the due date keeps the calendar; otherwise repeated reviews would skip intervals.
        val isEarly = review != null && review.dueDate.isAfter(today)
        val next = if (isEarly) checkNotNull(review) else ReviewSchedule(
            subject = review?.subject ?: subject,
            dueDate = SpacedRepetitionSchedule.dueDate(today, interval),
            intervalIndex = interval,
            id = review?.id ?: stableReviewId(accountId, subject)
        )
        val cardCount = if (extraPart) {
            settings.cardCount
        } else {
            FlashcardReviewPlanner.nextCardCount(settings.cardCount, ratings.values)
        }

        // Without a description, so the review is not sent as study material when generating questions.
        val study = StudyEntry(today, next.subject, description = "", durationMinutes = durationMinutes, id = sessionId)

        if (isEarly) {
            this.studyTables.writeStudy(accountId, study)
        } else {
            this.studyTables.writeStudyAndReview(accountId, study, next)
        }

        this.saveFlashcardReviewSettings(accountId, subjectKey, settings.copy(cardCount = cardCount), sessionId)
        FlashcardReviewResult(next, cardCount)
    }

    fun loadFlashcards(accountId: String): List<StoredFlashcard> = this.sqLiteOpenHelper.readableDatabase.rawQuery(
        "SELECT subject, question, answer, id, wrong_options, short_answer, source_page_id, source_edited_at, " +
            "explanations FROM flashcards WHERE account_id = ? ORDER BY subject, id",
        arrayOf(accountId)
    ).use { cursor ->
        buildList {

            while (cursor.moveToNext()) {
                add(
                    StoredFlashcard(
                        cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3),
                        texts(JSONArray(cursor.getString(4))),
                        cursor.getString(5), cursor.getString(6), cursor.getString(7)?.let(Instant::parse),
                        texts(JSONArray(cursor.getString(8)))
                    )
                )
            }

        }
    }

    fun saveFlashcard(accountId: String, card: StoredFlashcard, creating: Boolean): Boolean = this.sqLiteOpenHelper.inTransaction {
        this.writeFlashcard(accountId, card, creating)
    }

    fun saveGeneratedFlashcards(accountId: String, cards: List<StoredFlashcard>): Boolean = this.sqLiteOpenHelper.inTransaction {
        require(cards.isNotEmpty())
        var changed = false

        for (card in cards) {

            if (this.writeFlashcard(accountId, card, creating = true)) changed = true
        }

        changed
    }

    private fun writeFlashcard(accountId: String, card: StoredFlashcard, creating: Boolean): Boolean {
        require(card.isValid() && UUID.fromString(card.id).toString() == card.id)
        val db = this.sqLiteOpenHelper.writableDatabase
        val payload = card.toPayload()
        val values = flashcardValues(accountId, card.id, payload)

        if (creating) {

            if (this.syncTables.alreadySubmitted("flashcards", FLASHCARD, accountId, card.id)) return false

            db.insertOrThrow("flashcards", null, values)
        } else {
            require(db.update("flashcards", values, "account_id = ? AND id = ?", arrayOf(accountId, card.id)) == 1)
        }

        this.syncTables.enqueueChange(accountId, FLASHCARD, card.id, UPSERT, payload)
        return true
    }

    /** Leaves alone a card changed since the check, by hand or on another device. */
    fun applyFlashcardRefresh(accountId: String, changes: List<FlashcardRefreshChange>): Boolean = this.sqLiteOpenHelper.inTransaction {
        require(changes.isNotEmpty())
        val current = this.loadFlashcards(accountId).associateBy { it.id }
        var applied = false

        for (change in changes) {

            if (current[change.original.id] != change.original) continue

            val replacement = change.replacement

            if (replacement == null) {
                this.sqLiteOpenHelper.writableDatabase.delete("flashcards", "account_id = ? AND id = ?", arrayOf(accountId, change.original.id))
                this.syncTables.enqueueChange(accountId, FLASHCARD, change.original.id, DELETE, null)
            } else {
                require(replacement.id == change.original.id)
                this.writeFlashcard(accountId, replacement, creating = false)
            }

            applied = true
        }

        applied
    }

    fun deleteFlashcard(accountId: String, id: String): Boolean = this.sqLiteOpenHelper.inTransaction {
        val removed = this.sqLiteOpenHelper.writableDatabase.delete("flashcards", "account_id = ? AND id = ?", arrayOf(accountId, id))

        if (removed > 0) {
            this.syncTables.enqueueChange(accountId, FLASHCARD, id, DELETE, null)
        }

        removed > 0
    }
}
