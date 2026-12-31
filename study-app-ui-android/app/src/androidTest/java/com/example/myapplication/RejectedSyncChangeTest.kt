package com.example.myapplication

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.data.sync.SyncRejection
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RejectedSyncChangeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = this.instrumentation.targetContext
    private val date = LocalDate.of(2024, 2, 29)

    @Test
    fun discardRebasesLaterChangesForOnlyTheSameEntityAndKeepsTheLocalRecord() {
        val accountId = UUID.randomUUID().toString()
        val otherId = UUID.randomUUID().toString()
        val study = StudyEntry(this.date, "Física", "", 1441)
        val later = study.copy(durationMinutes = 1440)
        val neighbor = StudyEntry(this.date, "Matemática", "", 50)

        StudyDatabase(this.context).use { database ->
            database.replaceStudies(accountId, listOf(later, neighbor))
            database.enqueueStudyUpsert(accountId, study)
            database.enqueueStudyUpsert(accountId, neighbor)
            database.enqueueStudyUpsert(accountId, later)
            database.enqueueStudyUpsert(otherId, study)
            val pending = database.pendingChanges(accountId, 10)
            database.rejectPendingChange(accountId, pending[0].changeId, SyncRejection.INVALID_CHANGE)
            database.resolveRejectedChange(otherId, pending[0].changeId, null)
            assertEquals(3, database.pendingChanges(accountId, 10).size)
        }

        StudyDatabase(this.context).use { database ->
            val rejected = requireNotNull(database.rejectedChange(accountId))
            val otherBefore = database.pendingChanges(otherId, 10).single()
            database.resolveRejectedChange(accountId, rejected.change.changeId, null)
            assertNull(database.rejectedChange(accountId))
            val remaining = database.pendingChanges(accountId, 10)
            assertEquals(listOf(neighbor.id, later.id), remaining.map { it.entityId })
            assertEquals(listOf(0L, 0L), remaining.map { it.baseVersion })
            assertEquals(1440, remaining.last().payload!!.getInt("durationMinutes"))
            assertEquals(otherBefore.changeId, database.pendingChanges(otherId, 10).single().changeId)
            assertEquals(setOf(later, neighbor), database.loadStudies(accountId).toSet())
        }
    }

    @Test
    fun screenCorrectsAndDiscardsRejectedUploadsThenWorkerDrainsValidChanges() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val url = arguments.getString("t08ApiUrl")
        val accountId = arguments.getString("t08AccountId")
        val token = arguments.getString("t08Token")
        assumeNotNull(url, accountId, token)
        val owner = requireNotNull(accountId)
        val accessToken = requireNotNull(token)
        val studyApiClient = StudyApiClient(requireNotNull(url))
        val sessionStore = AccountSessionStore(this@RejectedSyncChangeTest.context)
        val currentContext = this@RejectedSyncChangeTest.context
        val studies = listOf(
            StudyEntry(this@RejectedSyncChangeTest.date, "Primeiro estudo", "", 25),
            StudyEntry(this@RejectedSyncChangeTest.date, "Duração a corrigir", "", 1441),
            StudyEntry(this@RejectedSyncChangeTest.date, "x".repeat(121), "", 40),
            StudyEntry(this@RejectedSyncChangeTest.date, "Último estudo", "", 50)
        )
        sessionStore.save(AccountSession(owner, "t08@example.test", accessToken, ""))
        currentContext.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit()

        try {
            StudyDatabase(currentContext).use { database ->
                database.replaceStudies(owner, studies)

                studies.forEach { database.enqueueStudyUpsert(owner, it) }

                val original = database.pendingChanges(owner, 10)
                this@RejectedSyncChangeTest.runWorker(owner, studyApiClient)
                assertEquals(original[1].changeId, database.rejectedChange(owner)?.change?.changeId)
                assertEquals(4, database.pendingChanges(owner, 10).size)

                ActivityScenario.launch(MainActivity::class.java).use {
                    this@RejectedSyncChangeTest.click(R.string.sync_rejected_banner)
                    val setText = AccessibilityAction.ACTION_SET_TEXT
                    val field = this@RejectedSyncChangeTest.awaitAction("1441", setText)
                    assertTrue(field.performAction(setText.id, Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "1440")
                    }))
                    val sqlite = database.writableDatabase
                    sqlite.execSQL(
                        "CREATE TRIGGER t14_rejection BEFORE DELETE ON sync_rejections " +
                            "BEGIN SELECT RAISE(ABORT, 'rejected correction'); END"
                    )
                    this@RejectedSyncChangeTest.click(R.string.sync_fix_and_retry)
                    this@RejectedSyncChangeTest.awaitAction(currentContext.getString(R.string.sync_rejected_save_error))
                    assertEquals(original[1].changeId, database.rejectedChange(owner)?.change?.changeId)
                    sqlite.execSQL("DROP TRIGGER t14_rejection")
                    sqlite.beginTransactionNonExclusive()
                    try {
                        this@RejectedSyncChangeTest.click(R.string.sync_fix_and_retry)
                        this@RejectedSyncChangeTest.awaitAction(
                            currentContext.getString(R.string.study_change_saving)
                        )
                    } finally {
                        sqlite.endTransaction()
                    }
                    this@RejectedSyncChangeTest.awaitAction(currentContext.getString(R.string.schedule_study))
                }

                val corrected = database.pendingChanges(owner, 10)[1]
                assertEquals(original[1].entityId, corrected.entityId)
                assertNotEquals(original[1].changeId, corrected.changeId)
                assertEquals(1440, database.loadStudies(owner).single { it.id == corrected.entityId }.durationMinutes)

                this@RejectedSyncChangeTest.runWorker(owner, studyApiClient)
                assertEquals(original[2].changeId, database.rejectedChange(owner)?.change?.changeId)

                ActivityScenario.launch(MainActivity::class.java).use {
                    this@RejectedSyncChangeTest.click(R.string.sync_rejected_banner)
                    this@RejectedSyncChangeTest.click(R.string.sync_discard_title)
                    this@RejectedSyncChangeTest.click(R.string.sync_discard_title)
                    this@RejectedSyncChangeTest.awaitAction(currentContext.getString(R.string.schedule_study))
                }

                this@RejectedSyncChangeTest.runWorker(owner, studyApiClient)
                assertNull(database.rejectedChange(owner))
                assertTrue(database.pendingChanges(owner, 10).isEmpty())
                assertEquals(4, database.loadStudies(owner).size)
                val remote = studyApiClient.synchronize(accessToken, 0, emptyList())
                assertEquals(listOf(studies[0].id, studies[1].id, studies[3].id), remote.changes.map { it.entityId })
            }
        } finally {
            sessionStore.clear()
        }
    }

    private suspend fun runWorker(accountId: String, studyApiClient: StudyApiClient) {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker = StudySyncWorker(appContext, workerParameters, studyApiClient)
        }
        val worker = TestListenableWorkerBuilder<StudySyncWorker>(this.context)
            .setWorkerFactory(factory)
            .setInputData(workDataOf(StudySyncWorker.ACCOUNT_ID_KEY to accountId))
            .build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
    }

    private fun click(label: Int) {
        val click = AccessibilityAction.ACTION_CLICK
        val node = this.awaitAction(this.context.getString(label), click)
        assertTrue(node.performAction(click.id))
    }

    private fun awaitAction(label: String, action: AccessibilityAction? = null): AccessibilityNodeInfo {
        val uiAutomation = this.instrumentation.uiAutomation
        val deadline = SystemClock.elapsedRealtime() + 10_000L

        do {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                uiAutomation.clearCache()
            }

            val nodes = uiAutomation.rootInActiveWindow?.let { this.visibleNodes(it).toList() }.orEmpty()
            val control = nodes.asSequence()
                .filter { it.text?.toString() == label }
                .flatMap { generateSequence(it) { node -> node.parent } }
                .firstOrNull { action == null || (it.isEnabled && action in it.actionList) }

            if (control != null) return control

            val scroll = AccessibilityAction.ACTION_SCROLL_FORWARD
            nodes.firstOrNull { scroll in it.actionList }?.performAction(scroll.id)
            SystemClock.sleep(200L)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("Control '$label' was not available.")
    }

    private fun visibleNodes(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {

        if (node.isVisibleToUser) yield(node)

        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { yieldAll(this@RejectedSyncChangeTest.visibleNodes(it)) }
        }

    }
}
