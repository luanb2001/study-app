package com.example.myapplication.feature.study.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.DELETE
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.FLASHCARD
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.REVIEW
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.SCHEDULED_STUDY
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.STUDY
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.SUBJECT_NOTION_SOURCE
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.UPSERT
import com.example.myapplication.feature.study.data.sync.AcceptedSyncChange
import com.example.myapplication.feature.study.data.sync.DownloadedSyncChange
import com.example.myapplication.feature.study.data.sync.PendingSyncChange
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.data.sync.RejectedSyncChange
import com.example.myapplication.feature.study.data.sync.SyncRejection
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import java.util.UUID
import org.json.JSONObject

internal class SyncTables(
    private val sqLiteOpenHelper: SQLiteOpenHelper
) {
    // A saved form can be restored after the user has already deleted its record.
    fun alreadySubmitted(table: String, entityType: String, accountId: String, entityId: String): Boolean {
        val db = this.sqLiteOpenHelper.writableDatabase
        return db.rawQuery(
            """
                SELECT 1 FROM $table WHERE account_id = ? AND id = ?
                UNION ALL
                SELECT 1 FROM pending_changes WHERE account_id = ? AND entity_type = ? AND entity_id = ?
                LIMIT 1
            """.trimIndent(),
            arrayOf(accountId, entityId, accountId, entityType, entityId)
        ).use { it.moveToFirst() } || this.serverVersion(db, accountId, entityType, entityId) > 0L
    }

    fun enqueueChange(
        accountId: String,
        entityType: String,
        entityId: String,
        operation: String,
        payload: JSONObject?
    ) {
        val db = this.sqLiteOpenHelper.writableDatabase
        val version = this.serverVersion(db, accountId, entityType, entityId)
        val pendingCount = db.rawQuery(
            """
                SELECT COUNT(*) FROM pending_changes
                WHERE account_id = ? AND entity_type = ? AND entity_id = ?
            """.trimIndent(),
            arrayOf(accountId, entityType, entityId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        val baseVersion = version + pendingCount
        db.insertOrThrow(
            "pending_changes",
            null,
            ContentValues().apply {
                put("change_id", UUID.randomUUID().toString())
                put("account_id", accountId)
                put("entity_type", entityType)
                put("entity_id", entityId)
                put("operation", operation)
                put("base_version", baseVersion)
                put("payload", payload?.toString())
                put("created_at", System.currentTimeMillis())
            }
        )
        db.execSQL(
            """
                UPDATE sync_conflicts SET local_operation = ?, local_payload = ?
                WHERE account_id = ? AND entity_type = ? AND entity_id = ?
            """.trimIndent(),
            arrayOf<Any?>(
                operation,
                payload?.toString(),
                accountId,
                entityType,
                entityId
            )
        )
    }

    fun pendingChangeCount(accountId: String): Int = this.sqLiteOpenHelper.readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM pending_changes WHERE account_id = ?",
        arrayOf(accountId)
    ).use { cursor ->
        cursor.moveToFirst()
        cursor.getInt(0)
    }

    fun pendingChanges(accountId: String, limit: Int): List<PendingSyncChange> =
        this.sqLiteOpenHelper.readableDatabase.rawQuery(
            """
                SELECT change_id, entity_type, entity_id, operation, base_version, payload
                FROM pending_changes WHERE account_id = ?
                ORDER BY created_at, rowid LIMIT ?
            """.trimIndent(),
            arrayOf(accountId, limit.toString())
        ).use { cursor ->
            buildList {

                while (cursor.moveToNext()) {
                    add(
                        PendingSyncChange(
                            changeId = cursor.getString(0),
                            entityType = cursor.getString(1),
                            entityId = cursor.getString(2),
                            operation = cursor.getString(3),
                            baseVersion = cursor.getLong(4),
                            payload = cursor.getString(5)?.let(::JSONObject)
                        )
                    )
                }

            }
        }

    fun rejectPendingChange(accountId: String, changeId: String, rejection: SyncRejection) {
        this.sqLiteOpenHelper.writableDatabase.execSQL(
            """
                INSERT OR REPLACE INTO sync_rejections(account_id, change_id, reason)
                SELECT account_id, change_id, ? FROM pending_changes WHERE account_id = ? AND change_id = ?
            """.trimIndent(),
            arrayOf(rejection.name, accountId, changeId)
        )
    }

    fun rejectedChange(accountId: String): RejectedSyncChange? = this.sqLiteOpenHelper.readableDatabase.rawQuery(
        """
            SELECT p.change_id, p.entity_type, p.entity_id, p.operation, p.base_version, p.payload, r.reason
            FROM sync_rejections r JOIN pending_changes p
              ON p.account_id = r.account_id AND p.change_id = r.change_id
            WHERE r.account_id = ?
        """.trimIndent(),
        arrayOf(accountId)
    ).use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        RejectedSyncChange(
            PendingSyncChange(
                cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3),
                cursor.getLong(4), cursor.getString(5)?.let(::JSONObject)
            ),
            SyncRejection.from(cursor.getString(6))
        )
    }

    fun resolveRejectedChange(accountId: String, changeId: String, correctedPayload: JSONObject?): Boolean =
        this.sqLiteOpenHelper.inTransaction {
            val rejected = this.rejectedChange(accountId)?.change ?: return@inTransaction false

            if (rejected.changeId != changeId) return@inTransaction false

            val db = this.sqLiteOpenHelper.writableDatabase
            val selected = arrayOf(accountId, changeId)
            val later = arrayOf(accountId, rejected.entityType, rejected.entityId, rejected.baseVersion.toString())
            val laterChanges = "account_id = ? AND entity_type = ? AND entity_id = ? AND base_version > ?"

            if (correctedPayload == null) {
                db.delete("pending_changes", "account_id = ? AND change_id = ?", selected)
                db.execSQL("UPDATE pending_changes SET base_version = base_version - 1 WHERE $laterChanges", later)
            } else {
                check(rejected.operation == UPSERT)
                val correctedId = UUID.randomUUID().toString()
                db.update("pending_changes", ContentValues().apply {
                    put("change_id", correctedId)
                    put("payload", correctedPayload.toString())
                }, "account_id = ? AND change_id = ?", selected)
                val hasLaterChanges = db.rawQuery(
                    "SELECT 1 FROM pending_changes WHERE $laterChanges LIMIT 1", later
                ).use { it.moveToFirst() }

                if (!hasLaterChanges) {
                    this.applyChangeToLocalDatabase(
                        db, accountId, DownloadedSyncChange(
                            0, correctedId, rejected.entityType, rejected.entityId, UPSERT,
                            rejected.baseVersion, correctedPayload
                        ), replaceExisting = false
                    )
                }

            }

            db.delete("sync_rejections", "account_id = ? AND change_id = ?", selected)
            true
        }

    fun syncCursor(accountId: String): Long =
        this.sqLiteOpenHelper.readableDatabase.rawQuery(
            "SELECT cursor FROM sync_state WHERE account_id = ?",
            arrayOf(accountId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }

    fun applySyncPage(
        accountId: String,
        accepted: List<AcceptedSyncChange>,
        changes: List<DownloadedSyncChange>,
        cursor: Long
    ) {
        this.sqLiteOpenHelper.inTransaction {
            this.markAccepted(accountId, accepted)
            this.applyServerChanges(accountId, changes)
            this.saveSyncCursor(accountId, maxOf(this.syncCursor(accountId), cursor))
        }
    }

    private fun pendingChange(db: SQLiteDatabase, accountId: String, changeId: String): PendingEntity? =
        db.rawQuery(
            "SELECT entity_type, entity_id, operation FROM pending_changes WHERE account_id = ? AND change_id = ?",
            arrayOf(accountId, changeId)
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                PendingEntity(cursor.getString(0), cursor.getString(1), cursor.getString(2))
            } else {
                null
            }
        }

    fun markAccepted(accountId: String, accepted: List<AcceptedSyncChange>) {
        val db = this.sqLiteOpenHelper.writableDatabase
        db.beginTransaction()

        try {
            accepted.forEach { change ->
                val pending = this.pendingChange(db, accountId, change.changeId)

                if (pending != null) {
                    val currentVersion = this.serverVersion(db, accountId, pending.entityType, pending.entityId)

                    if (change.version > currentVersion) {
                        this.saveServerVersion(
                            db, accountId, pending.entityType, pending.entityId, change.version,
                            pending.operation == DELETE
                        )
                    }

                    db.delete("pending_changes", "account_id = ? AND change_id = ?", arrayOf(accountId, change.changeId))
                }

            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun applyServerChanges(accountId: String, changes: List<DownloadedSyncChange>) {
        val db = this.sqLiteOpenHelper.writableDatabase
        db.beginTransaction()

        try {
            changes.forEach { change ->
                val currentVersion = this.serverVersion(db, accountId, change.entityType, change.entityId)

                // Upload acknowledgements and conflict resolutions can be ahead of the download cursor.
                if (change.version < currentVersion) return@forEach

                val localChanges = db.rawQuery(
                    """
                        SELECT COUNT(*) FROM pending_changes
                        WHERE account_id = ? AND entity_type = ? AND entity_id = ?
                    """.trimIndent(),
                    arrayOf(accountId, change.entityType, change.entityId)
                ).use { cursor ->
                    cursor.moveToFirst() && cursor.getInt(0) > 0
                }

                if (!localChanges) {
                    this.applyChangeToLocalDatabase(db, accountId, change)
                }

                this.saveServerVersion(
                    db,
                    accountId,
                    change.entityType,
                    change.entityId,
                    change.version,
                    change.operation == DELETE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun saveSyncCursor(accountId: String, cursor: Long) {
        this.sqLiteOpenHelper.writableDatabase.insertWithOnConflict(
            "sync_state",
            null,
            ContentValues().apply {
                put("account_id", accountId)
                put("cursor", cursor)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun recordConflict(accountId: String, conflict: PendingSyncConflict) {
        this.sqLiteOpenHelper.writableDatabase.execSQL(
            """
                INSERT OR REPLACE INTO sync_conflicts (
                    account_id, entity_type, entity_id, submitted_version, server_version,
                    server_operation, local_operation, local_payload, server_payload
                )
                SELECT account_id, entity_type, entity_id, ?, ?, ?, operation, payload, ?
                FROM pending_changes WHERE account_id = ? AND entity_type = ? AND entity_id = ?
                ORDER BY created_at DESC, rowid DESC LIMIT 1
            """.trimIndent(),
            arrayOf<Any?>(
                conflict.submittedVersion, conflict.serverVersion, conflict.serverOperation,
                conflict.serverPayload?.toString(), accountId, conflict.entityType, conflict.entityId
            )
        )
    }

    fun pendingConflicts(accountId: String): List<PendingSyncConflict> =
        this.sqLiteOpenHelper.readableDatabase.rawQuery(
            """
                SELECT entity_type, entity_id, submitted_version, server_version,
                    server_operation, local_operation, local_payload, server_payload
                FROM sync_conflicts WHERE account_id = ? ORDER BY entity_type, entity_id
            """.trimIndent(),
            arrayOf(accountId)
        ).use { cursor ->
            buildList {

                while (cursor.moveToNext()) {
                    add(
                        PendingSyncConflict(
                            entityType = cursor.getString(0),
                            entityId = cursor.getString(1),
                            submittedVersion = cursor.getLong(2),
                            serverVersion = cursor.getLong(3),
                            serverOperation = cursor.getString(4),
                            localOperation = cursor.getString(5),
                            localPayload = cursor.getString(6)?.let(::JSONObject),
                            serverPayload = cursor.getString(7)?.let(::JSONObject)
                        )
                    )
                }

            }
        }

    fun resolveConflict(accountId: String, conflict: PendingSyncConflict, keepServer: Boolean): Boolean =
        this.sqLiteOpenHelper.inTransaction {
            val current = this.pendingConflicts(accountId).firstOrNull {
                it.entityType == conflict.entityType && it.entityId == conflict.entityId
            } ?: return@inTransaction false

            if (current.copy(localPayload = null, serverPayload = null) !=
                conflict.copy(localPayload = null, serverPayload = null) ||
                current.localPayload?.toString() != conflict.localPayload?.toString() ||
                current.serverPayload?.toString() != conflict.serverPayload?.toString()
            ) {
                return@inTransaction false
            }

            val db = this.sqLiteOpenHelper.writableDatabase
            val entity = arrayOf(accountId, current.entityType, current.entityId)
            val filter = "account_id = ? AND entity_type = ? AND entity_id = ?"
            db.delete("pending_changes", filter, entity)
            this.saveServerVersion(
                db, accountId, current.entityType, current.entityId, current.serverVersion,
                current.serverOperation == DELETE
            )

            if (keepServer || (current.entityType == FLASHCARD && current.serverOperation == DELETE)) {
                this.applyChangeToLocalDatabase(
                    db,
                    accountId,
                    DownloadedSyncChange(
                        sequence = 0,
                        changeId = "",
                        entityType = current.entityType,
                        entityId = current.entityId,
                        operation = current.serverOperation,
                        version = current.serverVersion,
                        payload = current.serverPayload
                    ),
                    replaceExisting = false
                )
            } else {
                this.enqueueChange(
                    accountId, current.entityType, current.entityId, current.localOperation, current.localPayload
                )
            }

            db.delete("sync_conflicts", filter, entity)
            true
        }

    private fun applyChangeToLocalDatabase(
        db: SQLiteDatabase,
        accountId: String,
        change: DownloadedSyncChange,
        replaceExisting: Boolean = true
    ) {

        val table = when (change.entityType) {
            STUDY -> "study_entries"
            SCHEDULED_STUDY -> "scheduled_studies"
            FLASHCARD -> "flashcards"
            REVIEW -> "review_schedules"
            SUBJECT_NOTION_SOURCE -> "subject_notion_sources"
            else -> throw IllegalArgumentException("Unknown sync entity: ${change.entityType}")
        }

        if (change.operation == DELETE) {
            db.delete(
                table,
                "account_id = ? AND id = ?",
                arrayOf(accountId, change.entityId)
            )
            return
        }

        val payload = change.payload
            ?: throw IllegalArgumentException("A remote upsert is missing its payload.")

        val values = when (change.entityType) {
            STUDY -> ContentValues().apply {
                put("id", change.entityId)
                put("account_id", accountId)
                put("study_date", payload.getString("date"))
                put("subject", payload.getString("subject"))
                put("description", payload.optString("description"))
                put("duration_minutes", payload.getInt("durationMinutes"))
                put("session_count", payload.getInt("sessionCount"))
            }
            SCHEDULED_STUDY -> ContentValues().apply {
                put("id", change.entityId)
                put("account_id", accountId)
                put("study_date", payload.getString("date"))
                put("subject", payload.getString("subject"))
                put("session_count", payload.getInt("sessionCount"))
                put("study_minutes", payload.getInt("studyMinutes"))
                put("break_minutes", payload.getInt("breakMinutes"))
            }
            FLASHCARD -> flashcardValues(accountId, change.entityId, payload)
            SUBJECT_NOTION_SOURCE -> notionSourceValues(accountId, change.entityId, payload)
            REVIEW -> ContentValues().apply {
                put("id", change.entityId)
                put("account_id", accountId)
                put("subject_key", studySubjectKey(payload.getString("subject")))
                put("subject", payload.getString("subject"))
                put("due_date", payload.getString("dueDate"))
                put("interval_index", payload.getInt("intervalIndex"))
            }
            else -> throw IllegalArgumentException("Unknown sync entity: ${change.entityType}")
        }

        if (replaceExisting) {
            db.insertWithOnConflict(table, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        } else {
            upsertLocalEntity(db, table, accountId, change.entityId, values)
        }

    }

    private fun serverVersion(db: SQLiteDatabase, accountId: String, entityType: String, entityId: String): Long =
        db.rawQuery(
            """
                SELECT server_version FROM sync_entity_versions
                WHERE account_id = ? AND entity_type = ? AND entity_id = ?
            """.trimIndent(),
            arrayOf(accountId, entityType, entityId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }

    private fun saveServerVersion(
        db: SQLiteDatabase,
        accountId: String,
        entityType: String,
        entityId: String,
        version: Long,
        deleted: Boolean
    ) {
        db.insertWithOnConflict(
            "sync_entity_versions",
            null,
            ContentValues().apply {
                put("account_id", accountId)
                put("entity_type", entityType)
                put("entity_id", entityId)
                put("server_version", version)
                put("deleted", if (deleted) 1 else 0)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    private data class PendingEntity(val entityType: String, val entityId: String, val operation: String)
}
