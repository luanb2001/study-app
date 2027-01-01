package com.example.myapplication.feature.study.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.SUBJECT_NOTION_SOURCE
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.UPSERT
import com.example.myapplication.feature.study.domain.MAX_NOTION_FLASHCARD_PAGES
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import java.util.UUID
import org.json.JSONArray

internal object StudyDatabaseSchema {
    fun create(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE study_entries (
                id TEXT NOT NULL,
                account_id TEXT NOT NULL,
                study_date TEXT NOT NULL,
                subject TEXT NOT NULL,
                description TEXT NOT NULL,
                duration_minutes INTEGER NOT NULL,
                session_count INTEGER NOT NULL,
                PRIMARY KEY (account_id, id)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE scheduled_studies (
                id TEXT NOT NULL,
                account_id TEXT NOT NULL,
                study_date TEXT NOT NULL,
                subject TEXT NOT NULL,
                session_count INTEGER NOT NULL,
                study_minutes INTEGER NOT NULL,
                break_minutes INTEGER NOT NULL,
                PRIMARY KEY (account_id, id)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE review_schedules (
                id TEXT NOT NULL,
                account_id TEXT NOT NULL,
                subject_key TEXT NOT NULL,
                subject TEXT NOT NULL,
                due_date TEXT NOT NULL,
                interval_index INTEGER NOT NULL,
                PRIMARY KEY (account_id, id),
                UNIQUE (account_id, subject_key)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE sync_entity_versions (
                account_id TEXT NOT NULL,
                entity_type TEXT NOT NULL,
                entity_id TEXT NOT NULL,
                server_version INTEGER NOT NULL DEFAULT 0,
                deleted INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (account_id, entity_type, entity_id)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE pending_changes (
                change_id TEXT PRIMARY KEY,
                account_id TEXT NOT NULL,
                entity_type TEXT NOT NULL,
                entity_id TEXT NOT NULL,
                operation TEXT NOT NULL,
                base_version INTEGER NOT NULL,
                payload TEXT,
                created_at INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE sync_state (
                account_id TEXT PRIMARY KEY,
                cursor INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE sync_conflicts (
                account_id TEXT NOT NULL,
                entity_type TEXT NOT NULL,
                entity_id TEXT NOT NULL,
                submitted_version INTEGER NOT NULL,
                server_version INTEGER NOT NULL,
                server_operation TEXT NOT NULL,
                local_operation TEXT NOT NULL,
                local_payload TEXT,
                server_payload TEXT,
                PRIMARY KEY (account_id, entity_type, entity_id)
            )
        """.trimIndent())
        this.createSyncRejections(db)
        this.createFlashcards(db)
        this.createFlashcardReviews(db)
        this.createSubjectNotionSources(db)
        db.execSQL("CREATE INDEX idx_study_account_date ON study_entries(account_id, study_date)")
        db.execSQL("CREATE INDEX idx_scheduled_account_date ON scheduled_studies(account_id, study_date)")
        db.execSQL("CREATE INDEX idx_pending_account_created ON pending_changes(account_id, created_at)")
    }

    fun upgrade(db: SQLiteDatabase, oldVersion: Int) {

        if (oldVersion < 2) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS sync_entity_versions (
                    account_id TEXT NOT NULL,
                    entity_type TEXT NOT NULL,
                    entity_id TEXT NOT NULL,
                    server_version INTEGER NOT NULL DEFAULT 0,
                    deleted INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY (account_id, entity_type, entity_id)
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS pending_changes (
                    change_id TEXT PRIMARY KEY,
                    account_id TEXT NOT NULL,
                    entity_type TEXT NOT NULL,
                    entity_id TEXT NOT NULL,
                    operation TEXT NOT NULL,
                    base_version INTEGER NOT NULL,
                    payload TEXT,
                    created_at INTEGER NOT NULL
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS sync_state (
                    account_id TEXT PRIMARY KEY,
                    cursor INTEGER NOT NULL DEFAULT 0
                )
            """.trimIndent())
        }

        if (oldVersion < 3) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS sync_conflicts (
                    account_id TEXT NOT NULL,
                    entity_type TEXT NOT NULL,
                    entity_id TEXT NOT NULL,
                    submitted_version INTEGER NOT NULL,
                    server_version INTEGER NOT NULL,
                    server_operation TEXT NOT NULL,
                    local_operation TEXT NOT NULL,
                    local_payload TEXT,
                    server_payload TEXT,
                    PRIMARY KEY (account_id, entity_type, entity_id)
                )
            """.trimIndent())
        }

        if (oldVersion < 4) {
            this.createSyncRejections(db)
        }

        if (oldVersion < 5) {
            this.createFlashcards(db)
        }

        if (oldVersion < 6) {
            this.createFlashcardReviews(db)
        }

        // A table created above already has the column.
        if (oldVersion < 7 && !this.hasColumn(db, "flashcards", "wrong_options")) {
            db.execSQL("ALTER TABLE flashcards ADD COLUMN wrong_options TEXT NOT NULL DEFAULT '[]'")
        }

        if (oldVersion < 8 && !this.hasColumn(db, "flashcards", "short_answer")) {
            db.execSQL("ALTER TABLE flashcards ADD COLUMN short_answer TEXT")
        }

        if (oldVersion < 9) {
            this.createSubjectNotionSources(db)
            this.moveDeviceNotionSources(db)
        }

        if (oldVersion < 10 && !this.hasColumn(db, "flashcards", "source_page_id")) {
            db.execSQL("ALTER TABLE flashcards ADD COLUMN source_page_id TEXT")
            db.execSQL("ALTER TABLE flashcards ADD COLUMN source_edited_at TEXT")
        }

        if (oldVersion < 11 && !this.hasColumn(db, "flashcards", "explanations")) {
            db.execSQL("ALTER TABLE flashcards ADD COLUMN explanations TEXT NOT NULL DEFAULT '[]'")
        }

    }

    private fun hasColumn(db: SQLiteDatabase, table: String, column: String): Boolean =
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor.getString(cursor.getColumnIndexOrThrow("name")) else null }
                .any { it == column }
        }

    private fun createFlashcards(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE flashcards (
                account_id TEXT NOT NULL, id TEXT NOT NULL, subject TEXT NOT NULL,
                question TEXT NOT NULL, answer TEXT NOT NULL, wrong_options TEXT NOT NULL DEFAULT '[]', short_answer TEXT,
                source_page_id TEXT, source_edited_at TEXT, explanations TEXT NOT NULL DEFAULT '[]',
                PRIMARY KEY (account_id, id)
            )
        """.trimIndent())
    }

    private fun createSubjectNotionSources(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS subject_notion_sources (
                account_id TEXT NOT NULL, id TEXT NOT NULL, subject TEXT NOT NULL, subject_key TEXT NOT NULL,
                connection_id TEXT NOT NULL, page_id TEXT NOT NULL, page_title TEXT NOT NULL,
                PRIMARY KEY (account_id, id)
            )
        """.trimIndent())
    }

    /** Queues the links chosen before version 9, which existed only on this device, for synchronization. */
    private fun moveDeviceNotionSources(db: SQLiteDatabase) {
        val rows = db.rawQuery(
            "SELECT account_id, subject_key, notion_connection_id, notion_page_ids FROM flashcard_review_settings " +
                "WHERE notion_connection_id IS NOT NULL",
            null
        ).use { cursor ->
            buildList {

                while (cursor.moveToNext()) {
                    add(listOf(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3)))
                }

            }
        }

        for ((accountId, subjectKey, connectionId, pageIdsJson) in rows) {
            val subject = this.subjectName(db, accountId, subjectKey)
            val pageIds = JSONArray(pageIdsJson).let { ids -> (0 until ids.length()).map(ids::getString) }

            for (pageId in pageIds.distinct().take(MAX_NOTION_FLASHCARD_PAGES)) {
                val source = SubjectNotionSource(
                    notionSourceId(accountId, subjectKey, connectionId, pageId), subject, connectionId, pageId, ""
                )
                db.insertWithOnConflict(
                    "subject_notion_sources", null, notionSourceValues(accountId, source.id, source.toPayload()),
                    SQLiteDatabase.CONFLICT_IGNORE
                )
                // The open helper cannot reopen the database during an upgrade, so the change is queued here.
                db.insertOrThrow("pending_changes", null, ContentValues().apply {
                    put("change_id", UUID.randomUUID().toString())
                    put("account_id", accountId)
                    put("entity_type", SUBJECT_NOTION_SOURCE)
                    put("entity_id", source.id)
                    put("operation", UPSERT)
                    put("base_version", 0)
                    put("payload", source.toPayload().toString())
                    put("created_at", System.currentTimeMillis())
                })
            }

        }

        db.execSQL("UPDATE flashcard_review_settings SET notion_connection_id = NULL, notion_page_ids = '[]'")
    }

    private fun subjectName(db: SQLiteDatabase, accountId: String, subjectKey: String): String =
        db.rawQuery(
            """
                SELECT subject FROM flashcards WHERE account_id = ? AND lower(trim(subject)) = ?
                UNION ALL
                SELECT subject FROM study_entries WHERE account_id = ? AND lower(trim(subject)) = ?
                LIMIT 1
            """.trimIndent(),
            arrayOf(accountId, subjectKey, accountId, subjectKey)
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0).trim() else subjectKey }

    private fun createFlashcardReviews(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE flashcard_ratings (
                account_id TEXT NOT NULL, card_id TEXT NOT NULL, difficulty TEXT NOT NULL,
                reviewed_at INTEGER NOT NULL, PRIMARY KEY (account_id, card_id)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE flashcard_review_settings (
                account_id TEXT NOT NULL, subject_key TEXT NOT NULL, card_count INTEGER NOT NULL,
                notion_connection_id TEXT, notion_page_ids TEXT NOT NULL, last_session_id TEXT,
                PRIMARY KEY (account_id, subject_key)
            )
        """.trimIndent())
    }

    private fun createSyncRejections(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE sync_rejections (
                account_id TEXT PRIMARY KEY,
                change_id TEXT NOT NULL,
                reason TEXT NOT NULL
            )
        """.trimIndent())
    }
}
