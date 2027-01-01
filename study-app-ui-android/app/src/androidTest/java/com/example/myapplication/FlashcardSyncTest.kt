package com.example.myapplication

import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.core.data.remote.StudyApiException
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.domain.FlashcardRefreshChange
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardSyncTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val card = StoredFlashcard("Física", "Qual a unidade de força?", "Newton")

    @Test
    fun upgradingV4PreservesTheExistingQueueAndCursor() {
        val name = UUID.randomUUID().toString()
        val owner = "owner"
        val study = StudyEntry(LocalDate.now(), "Teste", "Estudo anterior", 25)

        try {
            val oldChange = StudyDatabase(this.context, name).use { db ->
                db.replaceStudies(owner, listOf(study))
                db.enqueueStudyUpsert(owner, study)
                db.saveSyncCursor(owner, 42)
                db.writableDatabase.execSQL("DROP TABLE flashcards")
                db.writableDatabase.execSQL("DROP TABLE flashcard_ratings")
                db.writableDatabase.execSQL("DROP TABLE flashcard_review_settings")
                db.writableDatabase.version = 4
                db.pendingChanges(owner, 10).single().changeId
            }

            StudyDatabase(this.context, name).use { db ->
                assertEquals(listOf(study), db.loadStudies(owner))
                assertEquals(42L, db.syncCursor(owner))
                assertEquals(oldChange, db.pendingChanges(owner, 10).single().changeId)
                assertTrue(db.saveFlashcard(owner, this.card, true))
                assertEquals(listOf(this.card), db.loadFlashcards(owner))
                assertEquals(2, db.pendingChangeCount(owner))
            }
        } finally {
            this.context.deleteDatabase(name)
        }
    }

    @Test
    fun upgradingV6KeepsCardsAndStoresWrongOptionsInThePayload() {
        val name = UUID.randomUUID().toString()
        val owner = "owner"

        try {
            StudyDatabase(this.context, name).use { db ->
                db.writableDatabase.execSQL("DROP TABLE flashcards")
                db.writableDatabase.execSQL("""
                    CREATE TABLE flashcards (
                        account_id TEXT NOT NULL, id TEXT NOT NULL, subject TEXT NOT NULL,
                        question TEXT NOT NULL, answer TEXT NOT NULL, PRIMARY KEY (account_id, id)
                    )
                """.trimIndent())
                db.writableDatabase.execSQL(
                    "INSERT INTO flashcards VALUES (?, ?, ?, ?, ?)",
                    arrayOf(owner, this.card.id, this.card.subject, this.card.question, this.card.answer)
                )
                db.writableDatabase.version = 6
            }

            val choice = this.card.copy(wrongOptions = listOf("Pascal", "Joule", "Watt"))
            val summarized = this.card.copy(
                id = UUID.randomUUID().toString(), answer = "Força é massa vezes aceleração. ".repeat(10).trim(),
                wrongOptions = listOf("Pascal", "Joule", "Watt"), shortAnswer = "Massa vezes aceleração"
            )

            StudyDatabase(this.context, name).use { db ->
                assertEquals(listOf(this.card), db.loadFlashcards(owner))
                assertTrue(db.saveFlashcard(owner, choice, false))
                assertTrue(db.saveFlashcard(owner, summarized, true))
                assertTrue(db.saveFlashcard(owner, this.card.copy(id = UUID.randomUUID().toString()), true))
            }

            StudyDatabase(this.context, name).use { db ->
                assertEquals(choice, db.loadFlashcards(owner).single { it.id == choice.id })
                assertEquals(summarized, db.loadFlashcards(owner).single { it.id == summarized.id })
                val payloads = db.pendingChanges(owner, 10).map { checkNotNull(it.payload) }
                assertEquals("Joule", payloads.first().getJSONArray("wrongOptions").getString(1))
                assertFalse(payloads.first().has("shortAnswer"))
                assertEquals("Massa vezes aceleração", payloads[1].getString("shortAnswer"))
                assertFalse(payloads.last().has("wrongOptions"))
                assertFalse(payloads.last().has("shortAnswer"))
            }
        } finally {
            this.context.deleteDatabase(name)
        }
    }

    @Test
    fun upgradingV9KeepsCardsAndARefreshKeepsTheHistoryOfACorrectedCard() {
        val name = UUID.randomUUID().toString()
        val owner = "owner"
        val pageId = UUID.randomUUID().toString()
        val generatedAt = Instant.parse("2026-12-20T10:00:00Z")

        try {
            StudyDatabase(this.context, name).use { db ->
                db.writableDatabase.execSQL("DROP TABLE flashcards")
                db.writableDatabase.execSQL("""
                    CREATE TABLE flashcards (
                        account_id TEXT NOT NULL, id TEXT NOT NULL, subject TEXT NOT NULL,
                        question TEXT NOT NULL, answer TEXT NOT NULL, wrong_options TEXT NOT NULL DEFAULT '[]',
                        short_answer TEXT, PRIMARY KEY (account_id, id)
                    )
                """.trimIndent())
                db.writableDatabase.execSQL(
                    "INSERT INTO flashcards (account_id, id, subject, question, answer) VALUES (?, ?, ?, ?, ?)",
                    arrayOf(owner, this.card.id, this.card.subject, this.card.question, this.card.answer)
                )
                db.writableDatabase.version = 9
            }

            val generated = StoredFlashcard(
                "Física", "Qual a fórmula da força?", "Massa vezes aceleração",
                wrongOptions = listOf("Massa vezes tempo", "Peso vezes área", "Energia por tempo"),
                sourcePageId = pageId, sourceEditedAt = generatedAt
            )
            val removed = generated.copy(id = UUID.randomUUID().toString(), question = "Quem a descreveu?",
                answer = "Newton", wrongOptions = listOf("Kepler", "Galileu", "Hooke"))
            val editedElsewhere = generated.copy(id = UUID.randomUUID().toString(), question = "Qual a unidade?",
                answer = "Newton", wrongOptions = listOf("Joule", "Watt", "Pascal"))

            StudyDatabase(this.context, name).use { db ->
                // An older card has no source and is never marked.
                assertEquals(listOf(this.card), db.loadFlashcards(owner))
                assertTrue(db.saveGeneratedFlashcards(owner, listOf(generated, removed, editedElsewhere)))
                db.writableDatabase.execSQL(
                    "INSERT INTO flashcard_ratings VALUES (?, ?, 'HARD', 1)", arrayOf<Any?>(owner, generated.id)
                )
                // Edited by hand after the check: it lost its source and must stay as it is.
                assertTrue(db.saveFlashcard(owner, editedElsewhere.copy(answer = "N", sourcePageId = null,
                    sourceEditedAt = null), false))
            }

            val pageEdited = Instant.parse("2026-12-21T09:00:00Z")
            val corrected = generated.copy(answer = "Massa vezes a aceleração resultante", sourceEditedAt = pageEdited)

            StudyDatabase(this.context, name).use { db ->
                val payload = checkNotNull(db.pendingChanges(owner, 10).first().payload)
                assertEquals(pageId, payload.getString("sourcePageId"))
                assertEquals(generatedAt, Instant.parse(payload.getString("sourceEditedAt")))
                assertFalse(checkNotNull(db.pendingChanges(owner, 10).last().payload).has("sourcePageId"))

                assertTrue(db.applyFlashcardRefresh(owner, listOf(
                    FlashcardRefreshChange(generated, corrected),
                    FlashcardRefreshChange(removed, null),
                    FlashcardRefreshChange(editedElsewhere, editedElsewhere.copy(answer = "Força"))
                )))

                val cards = db.loadFlashcards(owner).associateBy { it.id }
                assertEquals(corrected, cards[generated.id])
                assertFalse(removed.id in cards)
                assertEquals("N", cards[editedElsewhere.id]?.answer)
                db.readableDatabase.rawQuery(
                    "SELECT difficulty FROM flashcard_ratings WHERE card_id = ?", arrayOf(generated.id)
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("HARD", cursor.getString(0))
                }
                // Nothing left to apply.
                assertFalse(db.applyFlashcardRefresh(owner, listOf(FlashcardRefreshChange(removed, null))))
            }
        } finally {
            this.context.deleteDatabase(name)
        }
    }

    @Test
    fun upgradingV10KeepsCardsAndStoresTheExplanationsInThePayload() {
        val name = UUID.randomUUID().toString()
        val owner = "owner"

        try {
            StudyDatabase(this.context, name).use { db ->
                assertTrue(db.saveFlashcard(owner, this.card, true))
                db.writableDatabase.execSQL("ALTER TABLE flashcards DROP COLUMN explanations")
                db.writableDatabase.version = 10
            }

            val explained = this.card.copy(
                wrongOptions = listOf("Pascal", "Joule", "Watt"),
                explanations = listOf("É kg·m/s².", "Mede pressão.", "Mede energia.", "Mede potência.")
            )

            StudyDatabase(this.context, name).use { db ->
                assertEquals(listOf(this.card), db.loadFlashcards(owner))
                assertTrue(db.saveFlashcard(owner, explained, false))
            }

            StudyDatabase(this.context, name).use { db ->
                assertEquals(listOf(explained), db.loadFlashcards(owner))
                val payloads = db.pendingChanges(owner, 10).map { checkNotNull(it.payload) }
                assertEquals("Mede pressão.", payloads.last().getJSONArray("explanations").getString(1))
            }
        } finally {
            this.context.deleteDatabase(name)
        }
    }

    @Test
    fun upgradingV8MovesTheChosenNotionPagesToLinksOfTheSubject() {
        val name = UUID.randomUUID().toString()
        val owner = "owner"
        val pages = (1..6).map { "pagina-$it" }

        try {
            StudyDatabase(this.context, name).use { db ->
                assertTrue(db.saveFlashcard(owner, this.card, true))
                db.writableDatabase.execSQL("DROP TABLE subject_notion_sources")
                db.writableDatabase.execSQL(
                    "INSERT INTO flashcard_review_settings VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf<Any?>(owner, "física", 10, "conexao", JSONArray(pages + "pagina-1").toString(), null)
                )
                db.writableDatabase.version = 8
            }

            StudyDatabase(this.context, name).use { db ->
                val sources = db.loadSubjectNotionSources(owner)
                // At most five pages per subject, each once, named as the cards name the subject.
                assertEquals(pages.take(5), sources.map { it.pageId }.sorted())
                assertTrue(sources.all { it.subject == "Física" && it.connectionId == "conexao" && it.pageTitle == "" })
                val queued = db.pendingChanges(owner, 20).filter { it.entityType == "SUBJECT_NOTION_SOURCE" }
                assertEquals(sources.map { it.id }.toSet(), queued.map { it.entityId }.toSet())
                assertTrue(queued.all { it.operation == "UPSERT" && it.baseVersion == 0L })
                assertEquals("conexao", queued.first().payload?.getString("connectionId"))
                assertEquals(5, db.loadFlashcardReviewState(owner, "Física").notionSources.size)
                // The old choice is cleared, so a later upgrade does not move it again.
                db.readableDatabase.rawQuery("SELECT notion_connection_id, notion_page_ids FROM flashcard_review_settings", null)
                    .use { cursor ->
                        assertTrue(cursor.moveToFirst())
                        assertTrue(cursor.isNull(0))
                        assertEquals("[]", cursor.getString(1))
                    }
            }
        } finally {
            this.context.deleteDatabase(name)
        }
    }

    @Test
    fun offlineChangesAreAtomicAndSurviveReopeningAndClaimingTheTrial() {
        val name = UUID.randomUUID().toString()
        val trial = "installation"
        val edited = this.card.copy(answer = "N")

        try {
            StudyDatabase(this.context, name).use { db ->
                db.writableDatabase.execSQL("""
                    CREATE TRIGGER fail_queue BEFORE INSERT ON pending_changes
                    BEGIN SELECT RAISE(ABORT, 'synthetic queue failure'); END
                """.trimIndent())
                assertThrows(SQLiteException::class.java) { db.saveFlashcard(trial, this.card, true) }
                assertTrue(db.loadFlashcards(trial).isEmpty())
                db.writableDatabase.execSQL("DROP TRIGGER fail_queue")
                assertTrue(db.saveFlashcard(trial, this.card, true))
            }

            StudyDatabase(this.context, name).use { db ->
                assertEquals(listOf(this.card), db.loadFlashcards(trial))
                assertTrue(db.saveFlashcard(trial, edited, false))
            }

            StudyDatabase(this.context, name).use { db ->
                assertEquals(listOf(edited), db.loadFlashcards(trial))
                assertEquals(listOf(0L, 1L), db.pendingChanges(trial, 10).map { it.baseVersion })
                db.claimDeviceData(trial, "owner")
                assertTrue(db.loadFlashcards(trial).isEmpty())
                assertEquals(0, db.pendingChangeCount(trial))
                assertEquals(edited.id, db.pendingChanges("owner", 10).single().entityId)
                assertEquals(listOf(edited), db.loadFlashcards("owner"))
                db.deleteAccountData("other")
                assertEquals(listOf(edited), db.loadFlashcards("owner"))
                db.deleteAccountData("owner")
                assertTrue(db.loadFlashcards("owner").isEmpty())
            }
        } finally {
            this.context.deleteDatabase(name)
        }
    }

    @Test
    fun twoAuthenticatedClientsResolveConcurrentEditsAndKeepRemoteDeletion() {
        val args = InstrumentationRegistry.getArguments()
        val password = args.getString("t18Password")
        assumeNotNull(password)
        val api = StudyApiClient(requireNotNull(args.getString("t18ApiUrl")))
        val a = api.authenticate("t18@example.test", requireNotNull(password))
        val b = api.authenticate("t18@example.test", password)
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        val winner = this.card.copy(answer = "Um newton")

        try {
            StudyDatabase(this.context, first).use { left ->
                StudyDatabase(this.context, second).use { right ->
                    left.saveFlashcard(a.accountId, this.card, true)
                    val originalUpload = left.pendingChanges(a.accountId, 100)
                    this.sync(api, left, a)
                    val originalPage = this.sync(api, right, b)
                    assertEquals(this.card, right.loadFlashcards(b.accountId).single { it.id == this.card.id })
                    right.saveFlashcard(b.accountId, this.card.copy(answer = "Edição offline"), false)
                    left.saveFlashcard(a.accountId, winner, false)
                    this.sync(api, left, a)
                    val editConflict = this.conflict(api, right, b)
                    assertEquals(winner.answer, editConflict.serverPayload?.getString("answer"))
                    assertTrue(right.resolveConflict(b.accountId, editConflict, keepServer = true))
                    this.sync(api, right, b)
                    assertEquals(winner, right.loadFlashcards(b.accountId).single { it.id == this.card.id })

                    right.saveFlashcard(b.accountId, winner.copy(question = "Edição atrasada"), false)
                    left.deleteFlashcard(a.accountId, this.card.id)
                    this.sync(api, left, a)
                    val deletion = this.conflict(api, right, b)
                    assertEquals(StudyDatabase.DELETE, deletion.serverOperation)
                    assertTrue(right.resolveConflict(b.accountId, deletion, keepServer = true))
                    right.applySyncPage(b.accountId, emptyList(), originalPage.changes, originalPage.cursor)
                    assertFalse(right.loadFlashcards(b.accountId).any { it.id == this.card.id })
                    api.synchronize(a.accessToken, 0, originalUpload)
                    this.sync(api, right, b)
                    this.sync(api, left, a)
                    assertFalse(right.loadFlashcards(b.accountId).any { it.id == this.card.id })
                    assertFalse(left.loadFlashcards(a.accountId).any { it.id == this.card.id })
                    assertEquals(0, right.pendingChangeCount(b.accountId))
                }
            }
        } finally {
            this.context.deleteDatabase(first)
            this.context.deleteDatabase(second)
        }
    }

    private fun sync(api: StudyApiClient, db: StudyDatabase, session: AccountSession) =
        api.synchronize(session.accessToken, db.syncCursor(session.accountId),
            db.pendingChanges(session.accountId, 100)).also {
            db.applySyncPage(session.accountId, it.accepted, it.changes, it.cursor)
        }

    private fun conflict(api: StudyApiClient, db: StudyDatabase, session: AccountSession): PendingSyncConflict {
        val error = assertThrows(StudyApiException::class.java) { this.sync(api, db, session) }
        assertEquals(409, error.statusCode)
        val body = JSONObject(error.responseBody)
        db.recordConflict(session.accountId, PendingSyncConflict(body.getString("entityType"),
            body.getString("entityId"), body.getLong("submittedVersion"), body.getLong("currentVersion"),
            body.getString("serverOperation"), "", null, body.optJSONObject("serverPayload")))
        return db.pendingConflicts(session.accountId).single()
    }
}
