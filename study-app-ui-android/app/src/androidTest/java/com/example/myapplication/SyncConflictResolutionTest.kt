package com.example.myapplication

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.WorkManagerImpl
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.DownloadedSyncChange
import com.example.myapplication.feature.study.data.sync.PendingSyncChange
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.net.InetAddress
import java.net.ServerSocket
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncConflictResolutionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = this.instrumentation.targetContext
    private val date = LocalDate.of(2024, 2, 29)

    @Test
    fun keepServerPreservesRemoteDeletionAndResumesUnrelatedUpload() {
        this.exerciseChoice("Server", keepServer = true)
    }

    @Test
    fun keepDeviceRebasesLocalDeletionAndResumesUnrelatedUpload() {
        this.exerciseChoice("Device", keepServer = false)
    }

    @Test
    @SuppressLint("RestrictedApi")
    fun terminalErrorCanBeRetriedFromTheScreenWithTheSamePendingChange() {
        val arguments = InstrumentationRegistry.getArguments()
        val url = arguments.getString("t14ApiUrl")
        val account = arguments.getString("t14Account")
        val token = arguments.getString("t14Token")
        assumeNotNull(url, account, token)
        val owner = requireNotNull(account)
        val accessToken = requireNotNull(token)
        val api = StudyApiClient(requireNotNull(url))
        // The test gateway rejects the first batch. The retry reaches the regular backend.
        val gateway = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val unavailable = StudyApiClient("http://127.0.0.1:${gateway.localPort}")
        this.configureWorker { if (gateway.isClosed) api else unavailable }
        val store = AccountSessionStore(this.context)
        val workName = "study-sync-$owner"
        try {
            thread(name = "sync-test-gateway", isDaemon = true) {
                gateway.accept().use { request ->
                    request.soTimeout = 10_000
                    val reader = request.getInputStream().bufferedReader(Charsets.US_ASCII)
                    var contentLength = 0
                    var header = reader.readLine()

                    while (!header.isNullOrEmpty()) {

                        if (header.startsWith("Content-Length:", ignoreCase = true)) {
                            contentLength = header.substringAfter(':').trim().toInt()
                        }

                        header = reader.readLine()
                    }

                    repeat(contentLength) { reader.read() }
                    request.getOutputStream().write(
                        "HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                            .toByteArray(Charsets.US_ASCII)
                    )
                }
            }

            store.save(AccountSession(owner, "retry@example.test", accessToken, ""))
            this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean("has_completed_onboarding", true).commit()
            StudyDatabase(this.context).use { database ->
                val study = StudyEntry(this.date, "Nova tentativa", "", 25)
                database.replaceStudies(owner, listOf(study))
                database.enqueueStudyUpsert(owner, study)
                val changeId = database.pendingChanges(owner, 10).single().changeId

                ActivityScenario.launch(MainActivity::class.java).use {
                    val initial = this.awaitWork(workName, emptySet())
                    this.runScheduledWork(initial, WorkInfo.State.FAILED)
                    assertEquals(changeId, database.pendingChanges(owner, 10).single().changeId)
                    gateway.close()
                    this.click(this.context.getString(R.string.try_again))
                    val retry = this.awaitWork(workName, setOf(initial.id))
                    this.runScheduledWork(retry)
                    assertTrue(database.pendingChanges(owner, 10).isEmpty())
                    assertEquals(listOf(study), database.loadStudies(owner))
                    assertEquals(changeId, api.synchronize(accessToken, 0, emptyList()).changes.single().changeId)
                }
            }
        } finally {
            gateway.close()
            store.clear()
            this.closeTestWorker(workName)
        }
    }

    @Test
    fun olderDownloadPageCannotUndoResolvedDeletion() {
        val accountId = UUID.randomUUID().toString()
        val study = StudyEntry(this.date, "Física", "", 25)
        val old = DownloadedSyncChange(1, UUID.randomUUID().toString(), StudyDatabase.STUDY, study.id,
            StudyDatabase.UPSERT, 1, this.upsert(study).payload)
        val deletion = old.copy(sequence = 501, changeId = UUID.randomUUID().toString(),
            operation = StudyDatabase.DELETE, version = 2, payload = null)

        StudyDatabase(this.context).use { database ->
            database.applySyncPage(accountId, emptyList(), listOf(old), 1)
            database.enqueueStudyUpsert(accountId, study)
            database.recordConflict(accountId, PendingSyncConflict(
                StudyDatabase.STUDY, study.id, 1, 2, StudyDatabase.DELETE, "", null, null
            ))
            assertTrue(database.resolveConflict(accountId, database.pendingConflicts(accountId).single(), true))
        }

        StudyDatabase(this.context).use { database ->
            database.applySyncPage(accountId, emptyList(), listOf(old), 500)
            assertTrue(database.loadStudies(accountId).isEmpty())
            this.assertVersion(database, accountId, study.id, 2, deleted = true)
            assertEquals(500L, database.syncCursor(accountId))
            database.applySyncPage(accountId, emptyList(), listOf(deletion), 501)
            this.assertVersion(database, accountId, study.id, 2, deleted = true)
            assertEquals(501L, database.syncCursor(accountId))
        }
    }

    @SuppressLint("RestrictedApi")
    private fun exerciseChoice(suffix: String, keepServer: Boolean) {
        val args = InstrumentationRegistry.getArguments()
        val url = args.getString("t10ApiUrl")
        val accountId = args.getString("t10${suffix}Account")
        val token = args.getString("t10${suffix}Token")
        assumeNotNull(url, accountId, token)
        val owner = requireNotNull(accountId)
        val accessToken = requireNotNull(token)
        val api = StudyApiClient(requireNotNull(url))
        val original = StudyEntry(this.date, "Física inicial", "", 25)
        val local = original.copy(subject = "Física no dispositivo", durationMinutes = 40)
        val neighbor = StudyEntry(this.date, "Item seguinte da fila", "", 30)
        val remoteEdit = original.copy(subject = "Física no servidor", durationMinutes = 45)
        val initial = api.synchronize(accessToken, 0, listOf(this.upsert(original)))
        assertEquals(1L, initial.accepted.single().version)
        val latest = if (keepServer) this.deletion(original.id) else this.upsert(remoteEdit, 1)
        assertEquals(2L, api.synchronize(accessToken, initial.cursor, listOf(latest)).accepted.single().version)
        this.configureWorker { api }
        val sessionStore = AccountSessionStore(this.context)
        sessionStore.save(AccountSession(owner, "t10@example.test", accessToken, ""))
        this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit()
        val retryId = "study-sync-$owner"

        try {
            StudyDatabase(this.context).use { database ->
                // Mirror version 1 while leaving the cursor behind to exercise historical downloads on retry.
                database.applySyncPage(owner, emptyList(), initial.changes, 0)
                database.replaceStudies(owner, listOf(local, neighbor))
                database.enqueueStudyUpsert(owner, neighbor)
                database.enqueueStudyUpsert(owner, local)

                if (keepServer) {
                    database.enqueueStudyUpsert(owner, local)
                } else {
                    database.deleteStudyAndEnqueue(owner, original.id, emptyList())
                }

                val before = database.pendingChanges(owner, 10)
                assertEquals(listOf(0L, 1L, 2L), before.map { it.baseVersion })
                val banner = this.context.getString(
                    R.string.sync_error_label, this.context.getString(R.string.sync_error_conflict)
                )

                ActivityScenario.launch(MainActivity::class.java).use {
                    val first = this.awaitWork(retryId, emptySet())
                    assertNull(this.findNode(banner))
                    assertTrue(database.pendingConflicts(owner).isEmpty())
                    StudySyncWorker.enqueue(this.context, owner)
                    val follower = this.awaitWork(retryId, setOf(first.id))
                    this.runScheduledWork(first)
                    this.click(banner)
                    this.awaitNode(this.context.getString(R.string.sync_conflict_title))
                    this.awaitNode(this.context.getString(R.string.sync_conflict_deleted))
                    val conflict = database.pendingConflicts(owner).single()
                    assertEquals(1L, conflict.submittedVersion)
                    assertEquals(2L, conflict.serverVersion)
                    assertEquals(if (keepServer) StudyDatabase.DELETE else StudyDatabase.UPSERT, conflict.serverOperation)
                    assertEquals(if (keepServer) StudyDatabase.UPSERT else StudyDatabase.DELETE, conflict.localOperation)
                    assertEquals(before.map { it.changeId }, database.pendingChanges(owner, 10).map { it.changeId })
                    assertEquals(0L, database.syncCursor(owner))
                    this.runScheduledWork(follower)
                    val label = if (keepServer) R.string.sync_conflict_keep_server else R.string.sync_conflict_keep_local
                    val sqlite = database.writableDatabase
                    sqlite.execSQL(
                        "CREATE TRIGGER t14_conflict BEFORE DELETE ON sync_conflicts " +
                            "BEGIN SELECT RAISE(ABORT, 'conflict choice'); END"
                    )
                    this.click(this.context.getString(label))
                    this.awaitNode(this.context.getString(R.string.sync_conflict_save_error))
                    assertEquals(before.map { it.changeId }, database.pendingChanges(owner, 10).map { it.changeId })
                    sqlite.execSQL("DROP TRIGGER t14_conflict")
                    sqlite.beginTransactionNonExclusive()
                    try {
                        this.click(this.context.getString(label))
                        this.awaitNode(this.context.getString(R.string.study_change_saving))
                    } finally {
                        sqlite.endTransaction()
                    }
                    val retry = this.awaitWork(retryId, setOf(first.id, follower.id))
                    assertTrue(database.pendingConflicts(owner).isEmpty())
                    assertEquals(listOf(neighbor), database.loadStudies(owner))
                    this.assertVersion(database, owner, original.id, 2, deleted = keepServer)

                    val pending = database.pendingChanges(owner, 10)
                    assertEquals(before.first().changeId, pending.first().changeId)

                    if (keepServer) {
                        assertEquals(1, pending.size)
                    } else {
                        val rebased = pending[1]
                        assertEquals(2, pending.size)
                        assertEquals(original.id, rebased.entityId)
                        assertEquals(StudyDatabase.DELETE, rebased.operation)
                        assertNull(rebased.payload)
                        assertEquals(2L, rebased.baseVersion)
                        assertNotEquals(before.last().changeId, rebased.changeId)
                    }

                    this.runScheduledWork(retry)
                    val finalVersion = if (keepServer) 2L else 3L
                    this.assertVersion(database, owner, original.id, finalVersion, deleted = true)
                    this.assertVersion(database, owner, neighbor.id, 1, deleted = false)
                    assertTrue(database.pendingChanges(owner, 10).isEmpty())
                    assertEquals(listOf(neighbor), database.loadStudies(owner))
                    val remote = api.synchronize(accessToken, 0, emptyList())
                    val history = remote.changes.filter { it.entityId == original.id }
                    assertEquals(if (keepServer) listOf(1L, 2L) else listOf(1L, 2L, 3L), history.map { it.version })
                    assertEquals(StudyDatabase.DELETE, history.last().operation)
                    assertEquals(before.first().changeId, remote.changes.single { it.entityId == neighbor.id }.changeId)
                    assertEquals(remote.cursor, database.syncCursor(owner))
                    assertFalse(remote.hasMore)
                }
            }
        } finally {
            sessionStore.clear()
            this.closeTestWorker(retryId)
        }
    }

    @SuppressLint("RestrictedApi")
    private fun closeTestWorker(name: String) {
        try {
            WorkManager.getInstance(this.context).cancelUniqueWork(name).result.get(5, TimeUnit.SECONDS)
            WorkManagerTestInitHelper.closeWorkDatabase()
        } finally {
            WorkManagerImpl.setDelegate(null)
        }
    }

    private fun configureWorker(api: () -> StudyApiClient) {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker? = if (workerClassName == StudySyncWorker::class.java.name) {
                StudySyncWorker(appContext, workerParameters, api())
            } else {
                null
            }
        }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            this.context, Configuration.Builder().setWorkerFactory(factory).build()
        )
    }

    private fun awaitWork(name: String, previous: Set<UUID>): WorkInfo =
        this.await("work $name") {
            WorkManager.getInstance(this.context).getWorkInfosForUniqueWork(name).get(5, TimeUnit.SECONDS)
                .singleOrNull { it.id !in previous }
        }

    private fun runScheduledWork(work: WorkInfo, expected: WorkInfo.State = WorkInfo.State.SUCCEEDED) {
        val driver = requireNotNull(WorkManagerTestInitHelper.getTestDriver(this.context))
        driver.setAllConstraintsMet(work.id)
        val result = this.await("completion of ${work.id}") {
            WorkManager.getInstance(this.context).getWorkInfoById(work.id).get(5, TimeUnit.SECONDS)
                ?.takeIf { it.state.isFinished }
        }
        assertEquals(expected, result.state)
    }

    private fun assertVersion(database: StudyDatabase, accountId: String, entityId: String, version: Long, deleted: Boolean) {
        database.readableDatabase.rawQuery(
            "SELECT server_version, deleted FROM sync_entity_versions WHERE account_id=? AND entity_type=? AND entity_id=?",
            arrayOf(accountId, StudyDatabase.STUDY, entityId)
        ).use {
            assertTrue(it.moveToFirst())
            assertEquals(version, it.getLong(0))
            assertEquals(if (deleted) 1 else 0, it.getInt(1))
        }
    }

    private fun upsert(study: StudyEntry, baseVersion: Long = 0) = PendingSyncChange(
        UUID.randomUUID().toString(), StudyDatabase.STUDY, study.id, StudyDatabase.UPSERT, baseVersion,
        JSONObject().put("date", study.date.toString()).put("subject", study.subject)
            .put("description", study.description).put("durationMinutes", study.durationMinutes)
            .put("sessionCount", study.sessionCount)
    )

    private fun deletion(id: String) = PendingSyncChange(
        UUID.randomUUID().toString(), StudyDatabase.STUDY, id, StudyDatabase.DELETE, 1, null
    )

    private fun click(label: String) {
        val node = this.awaitNode(label)
        val control = generateSequence(node) { it.parent }.first { it.isClickable && it.isEnabled }
        assertTrue(control.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun awaitNode(label: String): AccessibilityNodeInfo = this.await(label) { this.findNode(label) }

    private fun findNode(label: String): AccessibilityNodeInfo? {
        val automation = this.instrumentation.uiAutomation

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            automation.clearCache()
        }

        return automation.rootInActiveWindow?.let { this.visibleNodes(it) }
            ?.firstOrNull { it.text?.toString() == label }
    }

    private fun visibleNodes(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {

        if (node.isVisibleToUser) yield(node)

        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { yieldAll(this@SyncConflictResolutionTest.visibleNodes(it)) }
        }

    }

    private fun <T : Any> await(label: String, find: () -> T?): T {
        val deadline = SystemClock.elapsedRealtime() + 15_000L

        do {
            find()?.let { return it }
            SystemClock.sleep(100L)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("Timed out waiting for $label")
    }
}
