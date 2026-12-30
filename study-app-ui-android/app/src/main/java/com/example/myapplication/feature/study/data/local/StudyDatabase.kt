package com.example.myapplication.feature.study.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.study.data.sync.AcceptedSyncChange
import com.example.myapplication.feature.study.data.sync.DownloadedSyncChange
import com.example.myapplication.feature.study.data.sync.PendingSyncChange
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.data.sync.RejectedSyncChange
import com.example.myapplication.feature.study.domain.FlashcardRating
import com.example.myapplication.feature.study.domain.FlashcardRefreshChange
import com.example.myapplication.feature.study.domain.FlashcardReviewPlanner
import com.example.myapplication.feature.study.domain.FlashcardReviewResult
import com.example.myapplication.feature.study.domain.FlashcardReviewSettings
import com.example.myapplication.feature.study.domain.FlashcardReviewState
import com.example.myapplication.feature.study.domain.SpacedRepetitionSchedule
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.isValidNotionSource
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.domain.MAX_NOTION_FLASHCARD_PAGES
import com.example.myapplication.feature.study.domain.model.stableReviewId
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class StudyDatabase internal constructor(context: Context, databaseName: String) : SQLiteOpenHelper(
    context.applicationContext,
    databaseName,
    null,
    DATABASE_VERSION
) {
    constructor(context: Context) : this(context, DATABASE_NAME)

    private val appContext = context.applicationContext

    init {
        super.writableDatabase
        this.migrateLegacyPreferences()
    }

    override fun onCreate(db: SQLiteDatabase) {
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

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {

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
                source_page_id TEXT, source_edited_at TEXT,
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

    /**
     * Pages chosen before version 9 stayed on this device. They become synchronized links, queued in the same
     * upgrade, and the old columns are cleared. The title is unknown until the page is chosen again.
     */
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
                    "subject_notion_sources", null, this.notionSourceValues(accountId, source.id, source.toPayload()),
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

    /** The name the subject is shown with; the old settings kept only its key. */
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

    fun loadFlashcardReviewState(accountId: String, subject: String): FlashcardReviewState = this.inTransaction {
        val subjectKey = studySubjectKey(subject)
        FlashcardReviewState(
            cards = this.loadFlashcards(accountId).filter { studySubjectKey(it.subject) == subjectKey },
            ratings = this.loadFlashcardRatings(accountId),
            settings = this.loadFlashcardReviewSettings(accountId, subjectKey).first,
            notionSources = this.loadSubjectNotionSources(accountId).filter { studySubjectKey(it.subject) == subjectKey }
        )
    }

    fun loadSubjectNotionSources(accountId: String): List<SubjectNotionSource> = super.readableDatabase.rawQuery(
        "SELECT id, subject, connection_id, page_id, page_title FROM subject_notion_sources " +
            "WHERE account_id = ? ORDER BY subject_key, page_title, id",
        arrayOf(accountId)
    ).use { cursor ->
        buildList {

            while (cursor.moveToNext()) {
                add(
                    SubjectNotionSource(
                        cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3),
                        cursor.getString(4)
                    )
                )
            }

        }
    }

    /**
     * Links the page to the subject, or renames a page already linked. Returns false when the subject already
     * has [MAX_NOTION_FLASHCARD_PAGES] other pages.
     */
    fun linkNotionPage(
        accountId: String, subject: String, connectionId: String, pageId: String, pageTitle: String
    ): Boolean = this.inTransaction {
        this.writeNotionSource(accountId, subject, connectionId, pageId, pageTitle)
    }

    fun unlinkNotionPage(accountId: String, id: String): Boolean = this.inTransaction {
        this.deleteNotionSource(accountId, id)
    }

    /**
     * The pages of [connectionId] chosen for the subject replace the ones linked before for that account. Pages of
     * other accounts stay. Returns false, changing nothing, when the subject would have too many pages.
     */
    fun replaceNotionPages(
        accountId: String, subject: String, connectionId: String, pages: Map<String, String>
    ): Boolean = this.inTransaction {
        val subjectKey = studySubjectKey(subject)
        val linked = this.loadSubjectNotionSources(accountId).filter { studySubjectKey(it.subject) == subjectKey }
        val others = linked.count { it.connectionId != connectionId }

        if (others + pages.size > MAX_NOTION_FLASHCARD_PAGES) return@inTransaction false

        linked
            .filter { it.connectionId == connectionId && it.pageId !in pages }
            .forEach { this.deleteNotionSource(accountId, it.id) }

        pages
            .filter { (pageId, title) ->
                linked.none { it.connectionId == connectionId && it.pageId == pageId && it.pageTitle == title.take(MAX_TITLE) }
            }
            .forEach { (pageId, title) -> this.writeNotionSource(accountId, subject, connectionId, pageId, title) }

        true
    }

    private fun writeNotionSource(
        accountId: String, subject: String, connectionId: String, pageId: String, pageTitle: String
    ): Boolean {
        val subjectKey = studySubjectKey(subject)
        val linked = this.loadSubjectNotionSources(accountId).filter { studySubjectKey(it.subject) == subjectKey }
        val existing = linked.firstOrNull { it.connectionId == connectionId && it.pageId == pageId }

        if (existing == null && linked.size >= MAX_NOTION_FLASHCARD_PAGES) return false

        val source = SubjectNotionSource(
            existing?.id ?: notionSourceId(accountId, subjectKey, connectionId, pageId),
            existing?.subject ?: subject.trim(), connectionId, pageId, pageTitle.trim().take(MAX_TITLE)
        )
        super.writableDatabase.insertWithOnConflict(
            "subject_notion_sources", null, this.notionSourceValues(accountId, source.id, source.toPayload()),
            SQLiteDatabase.CONFLICT_REPLACE
        )
        this.enqueueChange(accountId, SUBJECT_NOTION_SOURCE, source.id, UPSERT, source.toPayload())
        return true
    }

    private fun deleteNotionSource(accountId: String, id: String): Boolean {
        val removed = super.writableDatabase.delete(
            "subject_notion_sources", "account_id = ? AND id = ?", arrayOf(accountId, id)
        )

        if (removed > 0) this.enqueueChange(accountId, SUBJECT_NOTION_SOURCE, id, DELETE, null)

        return removed > 0
    }

    private fun SubjectNotionSource.toPayload() = JSONObject()
        .put("subject", this.subject).put("connectionId", this.connectionId).put("pageId", this.pageId)
        .put("pageTitle", this.pageTitle)

    private fun notionSourceValues(accountId: String, id: String, payload: JSONObject) = ContentValues().apply {
        put("account_id", accountId)
        put("id", id)
        put("subject", payload.getString("subject"))
        put("subject_key", studySubjectKey(payload.getString("subject")))
        put("connection_id", payload.getString("connectionId"))
        put("page_id", payload.getString("pageId"))
        put("page_title", payload.getString("pageTitle"))
    }

    private fun loadFlashcardRatings(accountId: String): Map<String, FlashcardRating> =
        super.readableDatabase.rawQuery(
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

    /** Returns the settings and the ID of the last completed session. */
    private fun loadFlashcardReviewSettings(
        accountId: String, subjectKey: String
    ): Pair<FlashcardReviewSettings, String?> = super.readableDatabase.rawQuery(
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
        super.writableDatabase.replaceOrThrow("flashcard_review_settings", null, values)
    }

    /**
     * Applies a review session once. Repeating the same [sessionId] returns the result already saved. An
     * [extraPart] keeps the size of the next review, which follows the reviews the calendar asks for.
     */
    fun completeFlashcardReviewAndEnqueue(
        accountId: String, sessionId: String, subject: String, ratings: Map<String, ReviewDifficulty>,
        durationMinutes: Int, extraPart: Boolean = false
    ): FlashcardReviewResult = this.inTransaction {
        val subjectKey = studySubjectKey(subject)
        val (settings, lastSessionId) = this.loadFlashcardReviewSettings(accountId, subjectKey)
        val review = this.loadReviews(accountId).firstOrNull { studySubjectKey(it.subject) == subjectKey }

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
            super.writableDatabase.replaceOrThrow("flashcard_ratings", null, values)
        }

        val interval = SpacedRepetitionSchedule.intervalIndexAfterReview(
            review?.intervalIndex ?: 0, FlashcardReviewPlanner.outcome(ratings.values)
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
            this.writeStudy(accountId, study)
        } else {
            this.writeStudyAndReview(accountId, study, next)
        }

        this.saveFlashcardReviewSettings(accountId, subjectKey, settings.copy(cardCount = cardCount), sessionId)
        FlashcardReviewResult(next, cardCount)
    }

    fun loadFlashcards(accountId: String): List<StoredFlashcard> = super.readableDatabase.rawQuery(
        "SELECT subject, question, answer, id, wrong_options, short_answer, source_page_id, source_edited_at " +
            "FROM flashcards WHERE account_id = ? ORDER BY subject, id",
        arrayOf(accountId)
    ).use { cursor ->
        buildList {

            while (cursor.moveToNext()) {
                add(
                    StoredFlashcard(
                        cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3),
                        this@StudyDatabase.wrongOptions(JSONArray(cursor.getString(4))),
                        cursor.getString(5), cursor.getString(6), cursor.getString(7)?.let(Instant::parse)
                    )
                )
            }

        }
    }

    fun saveFlashcard(accountId: String, card: StoredFlashcard, creating: Boolean): Boolean = this.inTransaction {
        this.writeFlashcard(accountId, card, creating)
    }

    fun saveGeneratedFlashcards(accountId: String, cards: List<StoredFlashcard>): Boolean = this.inTransaction {
        require(cards.isNotEmpty())
        var changed = false

        for (card in cards) {
            if (this.writeFlashcard(accountId, card, creating = true)) changed = true
        }

        changed
    }

    private fun writeFlashcard(accountId: String, card: StoredFlashcard, creating: Boolean): Boolean {
        require(card.isValid() && UUID.fromString(card.id).toString() == card.id)
        val db = super.writableDatabase
        val payload = card.toPayload()
        val values = this.flashcardValues(accountId, card.id, payload)

        if (creating) {

            if (this.alreadySubmitted("flashcards", FLASHCARD, accountId, card.id)) return false

            db.insertOrThrow("flashcards", null, values)
        } else {
            require(db.update("flashcards", values, "account_id = ? AND id = ?", arrayOf(accountId, card.id)) == 1)
        }

        this.enqueueChange(accountId, FLASHCARD, card.id, UPSERT, payload)
        return true
    }

    /**
     * Saves the confirmed result of a refresh at once. A card changed since the check, by hand or on another
     * device, is left as it is. Returns false when no card could be applied.
     */
    fun applyFlashcardRefresh(accountId: String, changes: List<FlashcardRefreshChange>): Boolean = this.inTransaction {
        require(changes.isNotEmpty())
        val current = this.loadFlashcards(accountId).associateBy { it.id }
        var applied = false

        for (change in changes) {

            if (current[change.original.id] != change.original) continue

            val replacement = change.replacement

            if (replacement == null) {
                super.writableDatabase.delete("flashcards", "account_id = ? AND id = ?", arrayOf(accountId, change.original.id))
                this.enqueueChange(accountId, FLASHCARD, change.original.id, DELETE, null)
            } else {
                require(replacement.id == change.original.id)
                this.writeFlashcard(accountId, replacement, creating = false)
            }

            applied = true
        }

        applied
    }

    fun deleteFlashcard(accountId: String, id: String): Boolean = this.inTransaction {
        val removed = super.writableDatabase.delete("flashcards", "account_id = ? AND id = ?", arrayOf(accountId, id))

        if (removed > 0) {
            this.enqueueChange(accountId, FLASHCARD, id, DELETE, null)
        }

        removed > 0
    }

    /** Cards without wrong options, a short answer or a source keep the payload of older cards. */
    private fun StoredFlashcard.toPayload() = JSONObject()
        .put("subject", this.subject).put("question", this.question).put("answer", this.answer)
        .apply {
            if (wrongOptions.isNotEmpty()) put("wrongOptions", JSONArray(wrongOptions))
            shortAnswer?.let { put("shortAnswer", it) }

            if (hasNotionSource) {
                put("sourcePageId", sourcePageId)
                put("sourceEditedAt", sourceEditedAt.toString())
            }

        }

    private fun flashcardValues(accountId: String, id: String, payload: JSONObject) = ContentValues().apply {
        put("account_id", accountId)
        put("id", id)
        put("subject", payload.getString("subject"))
        put("question", payload.getString("question"))
        put("answer", payload.getString("answer"))
        put("wrong_options", JSONArray(wrongOptions(payload.optJSONArray("wrongOptions") ?: JSONArray())).toString())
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

    private fun wrongOptions(options: JSONArray): List<String> = (0 until options.length()).map { options.getString(it) }

    private fun createSyncRejections(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE sync_rejections (
                account_id TEXT PRIMARY KEY,
                change_id TEXT NOT NULL,
                reason TEXT NOT NULL
            )
        """.trimIndent())
    }

    fun loadStudies(accountId: String): List<StudyEntry> =
        super.readableDatabase.rawQuery(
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
        val db = super.writableDatabase
        db.beginTransaction()

        try {

            studies.forEach { study ->
                this.upsertLocalEntity(db, "study_entries", accountId, study.id, this.studyValues(accountId, study))
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun recordStudyAndEnqueue(accountId: String, study: StudyEntry, review: ReviewSchedule) {
        this.inTransaction {
            this.writeStudyAndReview(accountId, study, review)
        }
    }

    fun recordStudyOnceAndEnqueue(
        accountId: String,
        study: StudyEntry,
        isReview: Boolean,
        scheduledStudyId: String
    ): Boolean =
        this.inTransaction {
            if (this.alreadySubmitted("study_entries", STUDY, accountId, study.id)) return@inTransaction false

            val existingReview = super.writableDatabase.rawQuery(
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

    private fun writeStudyAndReview(accountId: String, study: StudyEntry, review: ReviewSchedule) {
        this.writeStudy(accountId, study)
        this.saveReviewAndEnqueue(accountId, review)
    }

    private fun writeStudy(accountId: String, study: StudyEntry) {
        this.upsertLocalEntity(
            super.writableDatabase, "study_entries", accountId, study.id, this.studyValues(accountId, study)
        )
        this.enqueueStudyUpsert(accountId, study)
    }

    fun saveReviewAndEnqueue(accountId: String, review: ReviewSchedule) {
        this.inTransaction {
            this.upsertLocalEntity(
                super.writableDatabase, "review_schedules", accountId, review.id, this.reviewValues(accountId, review)
            )
            this.enqueueReviewUpsert(accountId, review)
        }
    }

    fun scheduleStudyAndEnqueue(accountId: String, study: ScheduledStudy): Boolean =
        this.inTransaction {
            if (this.alreadySubmitted("scheduled_studies", SCHEDULED_STUDY, accountId, study.id)) {
                return@inTransaction false
            }

            super.writableDatabase.insertOrThrow("scheduled_studies", null, this.scheduledValues(accountId, study))
            this.enqueueScheduledStudyUpsert(accountId, study)
            true
        }

    fun rescheduleReviewAndEnqueue(accountId: String, reviewId: String, newDate: LocalDate): Boolean =
        this.inTransaction {
            val current = super.writableDatabase.rawQuery(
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

            super.writableDatabase.update(
                "review_schedules",
                ContentValues().apply { put("due_date", newDate.toString()) },
                "account_id = ? AND id = ?",
                arrayOf(accountId, reviewId)
            )
            this.enqueueReviewUpsert(accountId, current.copy(dueDate = newDate))
            true
        }

    fun deleteStudyAndReviewIfLast(accountId: String, studyId: String): Boolean =
        this.inTransaction {
            val db = super.writableDatabase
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
        this.inTransaction {
            this.deleteStudy(accountId, studyId)
            this.enqueueStudyDelete(accountId, studyId)
            this.deleteReviews(accountId, reviewIds)

            reviewIds.forEach { reviewId ->
                this.enqueueReviewDelete(accountId, reviewId)
            }

        }
    }

    fun cancelScheduledStudyAndEnqueue(accountId: String, studyId: String): Boolean =
        this.inTransaction {

            if (this.deleteScheduledStudy(accountId, studyId) == 0) return@inTransaction false

            this.enqueueScheduledStudyDelete(accountId, studyId)
            true
        }

    // A saved form can be restored after the user has already deleted its record.
    private fun alreadySubmitted(table: String, entityType: String, accountId: String, entityId: String): Boolean {
        val db = super.writableDatabase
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

    private fun <T> inTransaction(operation: () -> T): T {
        val db = super.writableDatabase
        db.beginTransaction()

        try {
            val result = operation()
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    fun enqueueStudyUpsert(accountId: String, study: StudyEntry) {
        enqueueChange(accountId, STUDY, study.id, UPSERT, study.toPayload())
    }

    fun enqueueStudyDelete(accountId: String, studyId: String) {
        enqueueChange(accountId, STUDY, studyId, DELETE, null)
    }

    fun deleteStudy(accountId: String, studyId: String) {
        super.writableDatabase.delete(
            "study_entries",
            "account_id = ? AND id = ?",
            arrayOf(accountId, studyId)
        )
    }

    fun loadScheduledStudies(accountId: String): List<ScheduledStudy> =
        super.readableDatabase.rawQuery(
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
        val db = super.writableDatabase
        db.beginTransaction()

        try {

            studies.forEach { study ->
                this.upsertLocalEntity(db, "scheduled_studies", accountId, study.id, this.scheduledValues(accountId, study))
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun enqueueScheduledStudyUpsert(accountId: String, study: ScheduledStudy) {
        enqueueChange(accountId, SCHEDULED_STUDY, study.id, UPSERT, study.toPayload())
    }

    fun enqueueScheduledStudyDelete(accountId: String, studyId: String) {
        enqueueChange(accountId, SCHEDULED_STUDY, studyId, DELETE, null)
    }

    fun deleteScheduledStudy(accountId: String, studyId: String): Int =
        super.writableDatabase.delete(
            "scheduled_studies",
            "account_id = ? AND id = ?",
            arrayOf(accountId, studyId)
        )

    fun loadReviews(accountId: String): List<ReviewSchedule> =
        super.readableDatabase.rawQuery(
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

    private fun Cursor.toReviewSchedule() = ReviewSchedule(
        id = this.getString(0), subject = this.getString(1),
        dueDate = LocalDate.parse(this.getString(2)), intervalIndex = this.getInt(3)
    )

    fun replaceReviews(accountId: String, reviews: List<ReviewSchedule>) {
        val db = super.writableDatabase
        db.beginTransaction()

        try {

            reviews.forEach { review ->
                this.upsertLocalEntity(db, "review_schedules", accountId, review.id, this.reviewValues(accountId, review))
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun enqueueReviewUpsert(accountId: String, review: ReviewSchedule) {
        enqueueChange(accountId, REVIEW, review.id, UPSERT, review.toPayload())
    }

    fun enqueueReviewDelete(accountId: String, reviewId: String) {
        enqueueChange(accountId, REVIEW, reviewId, DELETE, null)
    }

    fun deleteReviews(accountId: String, reviewIds: List<String>) {
        reviewIds.forEach { reviewId ->
            super.writableDatabase.delete(
                "review_schedules",
                "account_id = ? AND id = ?",
                arrayOf(accountId, reviewId)
            )
        }
    }

    fun enqueueChange(
        accountId: String,
        entityType: String,
        entityId: String,
        operation: String,
        payload: JSONObject?
    ) {
        val db = super.writableDatabase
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

    fun pendingChangeCount(accountId: String): Int = super.readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM pending_changes WHERE account_id = ?",
        arrayOf(accountId)
    ).use { cursor ->
        cursor.moveToFirst()
        cursor.getInt(0)
    }

    fun pendingChanges(accountId: String, limit: Int): List<PendingSyncChange> =
        super.readableDatabase.rawQuery(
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

    fun rejectPendingChange(accountId: String, changeId: String, reason: String) {
        super.writableDatabase.execSQL(
            """
                INSERT OR REPLACE INTO sync_rejections(account_id, change_id, reason)
                SELECT account_id, change_id, ? FROM pending_changes WHERE account_id = ? AND change_id = ?
            """.trimIndent(),
            arrayOf(reason, accountId, changeId)
        )
    }

    fun rejectedChange(accountId: String): RejectedSyncChange? = super.readableDatabase.rawQuery(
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
            cursor.getString(6)
        )
    }

    fun resolveRejectedChange(accountId: String, changeId: String, correctedPayload: JSONObject?): Boolean =
        this.inTransaction {
            val rejected = this.rejectedChange(accountId)?.change ?: return@inTransaction false

            if (rejected.changeId != changeId) return@inTransaction false

            val db = super.writableDatabase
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
        super.readableDatabase.rawQuery(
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
        this.inTransaction {
            this.markAccepted(accountId, accepted)
            this.applyServerChanges(accountId, changes)
            this.saveSyncCursor(accountId, maxOf(this.syncCursor(accountId), cursor))
        }
    }

    fun markAccepted(accountId: String, accepted: List<AcceptedSyncChange>) {
        val db = super.writableDatabase
        db.beginTransaction()

        try {
            accepted.forEach { change ->
                val pending = pendingChanges(accountId, Int.MAX_VALUE)
                    .firstOrNull { it.changeId == change.changeId }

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
        val db = super.writableDatabase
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
        super.writableDatabase.insertWithOnConflict(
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
        super.writableDatabase.execSQL(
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
        super.readableDatabase.rawQuery(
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
        this.inTransaction {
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

            val db = super.writableDatabase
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
            FLASHCARD -> this.flashcardValues(accountId, change.entityId, payload)
            SUBJECT_NOTION_SOURCE -> this.notionSourceValues(accountId, change.entityId, payload)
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
            this.upsertLocalEntity(db, table, accountId, change.entityId, values)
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

    internal fun deleteAccountData(accountId: String) = this.inTransaction {
        val db = super.writableDatabase
        val tables = listOf(
            "study_entries", "scheduled_studies", "review_schedules", "flashcards", "flashcard_ratings",
            "flashcard_review_settings", "subject_notion_sources", "pending_changes", "sync_entity_versions", "sync_state", "sync_conflicts", "sync_rejections"
        )

        tables.forEach { table -> db.delete(table, "account_id = ?", arrayOf(accountId)) }

    }

    fun claimDeviceData(installationId: String, accountId: String) {
        val db = super.writableDatabase
        db.beginTransaction()

        try {
            val scopes = arrayOf("", installationId)
            val studies = scopes.flatMap(::loadStudies).distinctBy { it.id }
            val schedules = scopes.flatMap(::loadScheduledStudies).distinctBy { it.id }
            val cards = scopes.flatMap(this::loadFlashcards)
            val notionSources = scopes.flatMap(this::loadSubjectNotionSources)
            val reviews = scopes.flatMap(::loadReviews).distinctBy { studySubjectKey(it.subject) }
            val accountReviews = this.loadReviews(accountId).associateBy { studySubjectKey(it.subject) }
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

            cards.forEach { this.enqueueChange(accountId, FLASHCARD, it.id, UPSERT, it.toPayload()) }

            db.delete("subject_notion_sources", "account_id IN (?, ?)", scopes)

            for (source in notionSources) {
                this.writeNotionSource(accountId, source.subject, source.connectionId, source.pageId, source.pageTitle)
            }


            studies.forEach { enqueueChange(accountId, STUDY, it.id, UPSERT, it.toPayload()) }

            schedules.forEach {
                enqueueChange(accountId, SCHEDULED_STUDY, it.id, UPSERT, it.toPayload())
            }

            reviews.forEach { review ->
                val subjectKey = studySubjectKey(review.subject)
                val claimedReview = review.copy(
                    id = accountReviews[subjectKey]?.id ?: stableReviewId(accountId, review.subject)
                )
                db.delete("review_schedules", "account_id IN (?, ?) AND subject_key = ?", arrayOf(*scopes, subjectKey))
                this.upsertLocalEntity(db, "review_schedules", accountId, claimedReview.id, this.reviewValues(accountId, claimedReview))
                this.enqueueReviewUpsert(accountId, claimedReview)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun assignLegacyTrialData(installationId: String) {
        val db = super.writableDatabase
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

    private fun migrateLegacyPreferences() {
        val prefs = this@StudyDatabase.appContext.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)

        if (prefs.getBoolean(LEGACY_MIGRATION_KEY, false)) return

        val db = super.writableDatabase
        db.beginTransaction()

        try {
            val studyJson = prefs.getString(LEGACY_STUDIES_KEY, "[]") ?: "[]"
            val studies = JSONArray(studyJson)

            for (index in 0 until studies.length()) {
                val item = studies.getJSONObject(index)
                val study = StudyEntry(
                    date = LocalDate.parse(item.getString("date")),
                    subject = item.getString("subject"),
                    description = item.optString("description"),
                    durationMinutes = item.getInt("durationMinutes"),
                    sessionCount = item.optInt("sessionCount", 1),
                    id = item.optString("id").ifBlank { UUID.randomUUID().toString() }
                )
                db.insertWithOnConflict(
                    "study_entries",
                    null,
                    this.studyValues("", study),
                    SQLiteDatabase.CONFLICT_IGNORE
                )
            }

            val scheduledJson = prefs.getString(LEGACY_SCHEDULED_KEY, "[]") ?: "[]"
            val scheduled = JSONArray(scheduledJson)

            for (index in 0 until scheduled.length()) {
                val item = scheduled.getJSONObject(index)
                val study = ScheduledStudy(
                    date = LocalDate.parse(item.getString("date")),
                    subject = item.getString("subject"),
                    sessionCount = item.getInt("sessionCount"),
                    studyMinutes = item.getInt("studyMinutes"),
                    breakMinutes = item.getInt("breakMinutes"),
                    id = item.optString("id").ifBlank { UUID.randomUUID().toString() }
                )
                db.insertWithOnConflict(
                    "scheduled_studies",
                    null,
                    this.scheduledValues("", study),
                    SQLiteDatabase.CONFLICT_IGNORE
                )
            }

            val reviewJson = prefs.getString(LEGACY_REVIEWS_KEY, "[]") ?: "[]"
            val reviews = JSONArray(reviewJson)

            for (index in 0 until reviews.length()) {
                val item = reviews.getJSONObject(index)
                val review = ReviewSchedule(
                    subject = item.getString("subject"),
                    dueDate = LocalDate.parse(item.getString("dueDate")),
                    intervalIndex = item.getInt("intervalIndex"),
                    id = item.optString("id").ifBlank { UUID.randomUUID().toString() }
                )
                db.insertWithOnConflict(
                    "review_schedules",
                    null,
                    this.reviewValues("", review),
                    SQLiteDatabase.CONFLICT_IGNORE
                )
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        prefs.edit()
            .remove(LEGACY_STUDIES_KEY)
            .remove(LEGACY_SCHEDULED_KEY)
            .remove(LEGACY_REVIEWS_KEY)
            .putBoolean(LEGACY_MIGRATION_KEY, true)
            .apply()
    }

    // Call within the batch transaction. Preserve rows omitted from the batch;
    // deletions are explicit operations with their own synchronization events.
    private fun upsertLocalEntity(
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

    private fun studyValues(accountId: String, study: StudyEntry) = ContentValues().apply {
        put("id", study.id)
        put("account_id", accountId)
        put("study_date", study.date.toString())
        put("subject", study.subject)
        put("description", study.description)
        put("duration_minutes", study.durationMinutes)
        put("session_count", study.sessionCount)
    }

    private fun scheduledValues(accountId: String, study: ScheduledStudy) = ContentValues().apply {
        put("id", study.id)
        put("account_id", accountId)
        put("study_date", study.date.toString())
        put("subject", study.subject)
        put("session_count", study.sessionCount)
        put("study_minutes", study.studyMinutes)
        put("break_minutes", study.breakMinutes)
    }

    private fun reviewValues(accountId: String, review: ReviewSchedule) = ContentValues().apply {
        put("id", review.id)
        put("account_id", accountId)
        put("subject_key", studySubjectKey(review.subject))
        put("subject", review.subject)
        put("due_date", review.dueDate.toString())
        put("interval_index", review.intervalIndex)
    }

    private fun StudyEntry.toPayload() = JSONObject()
        .put("date", date.toString())
        .put("subject", subject)
        .put("description", description)
        .put("durationMinutes", durationMinutes)
        .put("sessionCount", sessionCount)

    private fun ScheduledStudy.toPayload() = JSONObject()
        .put("date", date.toString())
        .put("subject", subject)
        .put("sessionCount", sessionCount)
        .put("studyMinutes", studyMinutes)
        .put("breakMinutes", breakMinutes)

    private fun ReviewSchedule.toPayload() = JSONObject()
        .put("id", id)
        .put("subject", subject)
        .put("dueDate", dueDate.toString())
        .put("intervalIndex", intervalIndex)

    companion object {
        private var sharedInstance: StudyDatabase? = null

        /**
         * The connection kept for the whole process by the screens and the reminder. Never close it: a write can
         * still be running when a screen leaves. Short jobs can open their own instance with `use`.
         */
        @Synchronized
        fun shared(context: Context): StudyDatabase =
            this.sharedInstance ?: StudyDatabase(context).also { this.sharedInstance = it }

        const val STUDY = "STUDY"
        const val SCHEDULED_STUDY = "SCHEDULED_STUDY"
        const val FLASHCARD = "FLASHCARD"
        const val REVIEW = "REVIEW"
        const val SUBJECT_NOTION_SOURCE = "SUBJECT_NOTION_SOURCE"
        private const val MAX_TITLE = 200
        const val UPSERT = "UPSERT"
        const val DELETE = "DELETE"
        private const val DATABASE_NAME = "study_app.db"
        private const val DATABASE_VERSION = 10
        private const val LEGACY_MIGRATION_KEY = "legacy_data_migrated_to_sqlite"
        private const val LEGACY_STUDIES_KEY = "user_study_entries"
        private const val LEGACY_SCHEDULED_KEY = "user_scheduled_studies"
        private const val LEGACY_REVIEWS_KEY = "review_schedules"
    }
}

/** The same page linked again to the same subject keeps its identity, also when two devices link it offline. */
internal fun notionSourceId(accountId: String, subjectKey: String, connectionId: String, pageId: String): String =
    UUID.nameUUIDFromBytes("$accountId:notion:$subjectKey:$connectionId:$pageId".toByteArray()).toString()
