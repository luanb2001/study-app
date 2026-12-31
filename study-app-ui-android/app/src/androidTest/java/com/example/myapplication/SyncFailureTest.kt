package com.example.myapplication

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.data.sync.SyncRejection
import com.example.myapplication.feature.study.data.sync.refusedSyncStatus
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.net.InetAddress
import java.net.ServerSocket
import java.time.LocalDate
import java.util.UUID
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncFailureTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val accountId = UUID.randomUUID().toString()
    private val sessionStore = AccountSessionStore(this.context)
    private val syncStatus =
        this.context.getSharedPreferences(StudySyncWorker.SYNC_STATUS_PREFERENCES, Context.MODE_PRIVATE)
    private val statusKey = "${StudySyncWorker.ERROR_KEY}.${this.accountId}"
    private val study = StudyEntry(LocalDate.now(), "Física", "", 25)
    private lateinit var changeId: String
    private var prepared = false

    @Before
    fun setUp() {
        assumeTrue("Use a test installation without a signed-in account.", this.sessionStore.load() == null)
        this.prepared = true
        this.sessionStore.save(AccountSession(this.accountId, "sync@example.invalid", "test-access", ""))
        StudyDatabase(this.context).use { database ->
            database.replaceStudies(this.accountId, listOf(this.study))
            database.enqueueStudyUpsert(this.accountId, this.study)
            this.changeId = database.pendingChanges(this.accountId, 10).single().changeId
        }
    }

    @After
    fun tearDown() {

        if (!this.prepared) return

        StudyDatabase(this.context).use { it.deleteAccountData(this.accountId) }
        this.syncStatus.edit().remove(this.statusKey).commit()
        this.sessionStore.clear()
    }

    @Test
    fun anAnswerThatIsNotFromTheApiIsRetriedAndShown() {
        assertEquals(ListenableWorker.Result.retry(), this.synchronize("200 OK", "<html>proxy</html>"))
        this.assertStopped(StudySyncWorker.RETRY_STATUS)
    }

    @Test
    fun aConflictWithoutItsDetailsIsRetriedAndShown() {
        assertEquals(ListenableWorker.Result.retry(), this.synchronize("409 Conflict", ""))
        this.assertStopped(StudySyncWorker.RETRY_STATUS)
    }

    @Test
    fun unknownDataUndoesTheWholePageAndAsksForAnUpdate() {
        val remote = StudyEntry(LocalDate.now(), "Química", "", 30)
        val known = this.change(1, StudyDatabase.STUDY, remote.id, JSONObject()
            .put("id", remote.id).put("date", remote.date.toString()).put("subject", remote.subject)
            .put("description", "").put("durationMinutes", 30).put("sessionCount", 1))
        val unknown = this.change(2, "FUTURE_TYPE", UUID.randomUUID().toString(), JSONObject())
        val body = JSONObject()
            .put("cursor", 2).put("hasMore", false)
            .put("accepted", JSONArray().put(JSONObject().put("changeId", this.changeId).put("version", 1)))
            .put("changes", JSONArray().put(known).put(unknown))

        assertEquals(ListenableWorker.Result.failure(), this.synchronize("200 OK", body.toString()))
        this.assertStopped(StudySyncWorker.UNKNOWN_DATA_STATUS)
    }

    @Test
    fun aDatabaseErrorIsRetriedAndShown() {
        StudyDatabase(this.context).use { database ->
            database.writableDatabase.execSQL(
                "CREATE TRIGGER sync_failure BEFORE DELETE ON pending_changes " +
                    "BEGIN SELECT RAISE(ABORT, 'synthetic failure'); END"
            )
            try {
                val body = JSONObject()
                    .put("cursor", 1).put("hasMore", false).put("changes", JSONArray())
                    .put("accepted", JSONArray().put(JSONObject().put("changeId", this.changeId).put("version", 1)))
                assertEquals(ListenableWorker.Result.retry(), this.synchronize("200 OK", body.toString()))
            } finally {
                database.writableDatabase.execSQL("DROP TRIGGER sync_failure")
            }
        }
        this.assertStopped(StudySyncWorker.RETRY_STATUS)
    }

    @Test
    fun aRefusalKeepsOnlyItsStatusSoTheNoticeFollowsTheLanguage() {
        val result = this.synchronize("403 Forbidden", """{"detail":"Texto do servidor"}""")
        assertTrue(result is ListenableWorker.Result.Failure)
        this.assertStopped(refusedSyncStatus(403))
    }

    @Test
    fun aRejectedChangeKeepsTheCodeOfTheServer() {
        this.assertRejected(SyncRejection.STUDY_DATE_IN_FUTURE, "STUDY_DATE_IN_FUTURE")
    }

    @Test
    fun aRejectionFromAServerWithoutCodesIsStillKept() {
        this.assertRejected(SyncRejection.INVALID_CHANGE, null)
    }

    private fun assertRejected(expected: SyncRejection, code: String?) {
        val body = JSONObject().put("changeId", this.changeId).put("detail", "Texto do servidor").put("code", code)
        assertEquals(ListenableWorker.Result.success(), this.synchronize("400 Bad Request", body.toString()))
        StudyDatabase(this.context).use { database ->
            assertEquals(expected, database.rejectedChange(this.accountId)?.rejection)
        }
    }

    private fun assertStopped(status: String) {
        assertEquals(status, this.syncStatus.getString(this.statusKey, null))
        StudyDatabase(this.context).use { database ->
            assertEquals(this.changeId, database.pendingChanges(this.accountId, 10).single().changeId)
            assertEquals(listOf(this.study), database.loadStudies(this.accountId))
            assertEquals(0L, database.syncCursor(this.accountId))
        }
    }

    private fun change(sequence: Long, type: String, id: String, payload: JSONObject) = JSONObject()
        .put("sequence", sequence).put("changeId", UUID.randomUUID().toString()).put("entityType", type)
        .put("entityId", id).put("operation", StudyDatabase.UPSERT).put("version", 1).put("payload", payload)

    private fun synchronize(status: String, body: String): ListenableWorker.Result =
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 20_000
            val gateway = thread(isDaemon = true) { this.answer(server, status, body.toByteArray()) }
            val api = StudyApiClient("http://127.0.0.1:${server.localPort}")
            val factory = object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context, workerClassName: String, workerParameters: WorkerParameters
                ): ListenableWorker = StudySyncWorker(appContext, workerParameters, api)
            }
            val worker = TestListenableWorkerBuilder<StudySyncWorker>(this.context)
                .setWorkerFactory(factory)
                .setInputData(workDataOf(StudySyncWorker.ACCOUNT_ID_KEY to this.accountId))
                .build()
            runBlocking { worker.doWork() }.also { gateway.join(5_000) }
        }

    private fun answer(server: ServerSocket, status: String, body: ByteArray) = server.accept().use { socket ->
        socket.soTimeout = 10_000
        val input = socket.getInputStream()
        val request = StringBuilder()

        while (!request.endsWith("\r\n\r\n")) {
            request.append(input.read().toChar())
        }

        val length = request.lines().single { it.startsWith("Content-Length:", ignoreCase = true) }
            .substringAfter(':').trim().toInt()
        repeat(length) { input.read() }
        socket.getOutputStream().write(
            "HTTP/1.1 $status\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray() + body
        )
    }
}
