package com.example.myapplication.feature.study.data.local

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.domain.model.isValidNotionSource
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.model.usableExplanations
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

internal fun SubjectNotionSource.toPayload() = JSONObject()
    .put("subject", this.subject).put("connectionId", this.connectionId).put("pageId", this.pageId)
    .put("pageTitle", this.pageTitle)

internal fun notionSourceValues(accountId: String, id: String, payload: JSONObject) = ContentValues().apply {
    put("account_id", accountId)
    put("id", id)
    put("subject", payload.getString("subject"))
    put("subject_key", studySubjectKey(payload.getString("subject")))
    put("connection_id", payload.getString("connectionId"))
    put("page_id", payload.getString("pageId"))
    put("page_title", payload.getString("pageTitle"))
}

internal fun StoredFlashcard.toPayload() = JSONObject()
    .put("subject", this.subject).put("question", this.question).put("answer", this.answer)
    .apply {

        if (wrongOptions.isNotEmpty()) put("wrongOptions", JSONArray(wrongOptions))
        shortAnswer?.let { put("shortAnswer", it) }

        if (hasNotionSource) {
            put("sourcePageId", sourcePageId)
            put("sourceEditedAt", sourceEditedAt.toString())
        }

        if (explanations.isNotEmpty()) put("explanations", JSONArray(explanations))

    }

internal fun flashcardValues(accountId: String, id: String, payload: JSONObject) = ContentValues().apply {
    put("account_id", accountId)
    put("id", id)
    put("subject", payload.getString("subject"))
    put("question", payload.getString("question"))
    put("answer", payload.getString("answer"))
    val wrongOptions = texts(payload.optJSONArray("wrongOptions") ?: JSONArray())
    put("wrong_options", JSONArray(wrongOptions).toString())
    val explanations = texts(payload.optJSONArray("explanations") ?: JSONArray())
    put("explanations", JSONArray(usableExplanations(wrongOptions, explanations)).toString())
    // optString would turn a missing short answer into an empty text.
    put("short_answer", if (payload.isNull("shortAnswer")) null else payload.getString("shortAnswer"))
    // Both or neither: a source half received could never be checked.
    val sourcePageId = if (payload.isNull("sourcePageId")) null else payload.getString("sourcePageId")
    val sourceEditedAt = if (payload.isNull("sourceEditedAt")) {
        null
    } else {
        runCatching { Instant.parse(payload.getString("sourceEditedAt")) }.getOrNull()
    }
    val hasSource = isValidNotionSource(sourcePageId, sourceEditedAt) && sourcePageId != null
    put("source_page_id", sourcePageId.takeIf { hasSource })
    put("source_edited_at", sourceEditedAt?.takeIf { hasSource }?.toString())
}

internal fun texts(values: JSONArray): List<String> = (0 until values.length()).map { values.getString(it) }

internal fun Cursor.toReviewSchedule() = ReviewSchedule(
    id = this.getString(0), subject = this.getString(1),
    dueDate = LocalDate.parse(this.getString(2)), intervalIndex = this.getInt(3)
)

// Call within the batch transaction. Preserve rows omitted from the batch;
// deletions are explicit operations with their own synchronization events.
internal fun upsertLocalEntity(
    db: SQLiteDatabase,
    table: String,
    accountId: String,
    entityId: String,
    values: ContentValues
) {
    val updatedRows = db.update(table, values, "account_id = ? AND id = ?", arrayOf(accountId, entityId))

    if (updatedRows == 0) {
        db.insertOrThrow(table, null, values)
    }

}

internal fun studyValues(accountId: String, study: StudyEntry) = ContentValues().apply {
    put("id", study.id)
    put("account_id", accountId)
    put("study_date", study.date.toString())
    put("subject", study.subject)
    put("description", study.description)
    put("duration_minutes", study.durationMinutes)
    put("session_count", study.sessionCount)
}

internal fun scheduledValues(accountId: String, study: ScheduledStudy) = ContentValues().apply {
    put("id", study.id)
    put("account_id", accountId)
    put("study_date", study.date.toString())
    put("subject", study.subject)
    put("session_count", study.sessionCount)
    put("study_minutes", study.studyMinutes)
    put("break_minutes", study.breakMinutes)
}

internal fun reviewValues(accountId: String, review: ReviewSchedule) = ContentValues().apply {
    put("id", review.id)
    put("account_id", accountId)
    put("subject_key", studySubjectKey(review.subject))
    put("subject", review.subject)
    put("due_date", review.dueDate.toString())
    put("interval_index", review.intervalIndex)
}

internal fun StudyEntry.toPayload() = JSONObject()
    .put("date", date.toString())
    .put("subject", subject)
    .put("description", description)
    .put("durationMinutes", durationMinutes)
    .put("sessionCount", sessionCount)

internal fun ScheduledStudy.toPayload() = JSONObject()
    .put("date", date.toString())
    .put("subject", subject)
    .put("sessionCount", sessionCount)
    .put("studyMinutes", studyMinutes)
    .put("breakMinutes", breakMinutes)

internal fun ReviewSchedule.toPayload() = JSONObject()
    .put("id", id)
    .put("subject", subject)
    .put("dueDate", dueDate.toString())
    .put("intervalIndex", intervalIndex)

/** Stable across devices: linking the same page offline on two of them must give the same ID. */
internal fun notionSourceId(accountId: String, subjectKey: String, connectionId: String, pageId: String): String =
    UUID.nameUUIDFromBytes("$accountId:notion:$subjectKey:$connectionId:$pageId".toByteArray()).toString()
