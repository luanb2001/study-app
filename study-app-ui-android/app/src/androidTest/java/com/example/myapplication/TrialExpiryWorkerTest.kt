package com.example.myapplication

import android.content.Context
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.TrialExpiryWorker
import com.example.myapplication.feature.account.data.local.TrialPeriodStore
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class TrialExpiryWorkerTest {
    private lateinit var context: Context
    private lateinit var studyDatabase: StudyDatabase
    private val installationId = "trial-test:${UUID.randomUUID()}"
    private val accountId = UUID.randomUUID().toString()
    private var previousTrialStart: Long? = null
    private var prepared = false
    private val study = StudyEntry(LocalDate.now().minusDays(1), "Kotlin", "Resumo", 25)
    private val scheduledStudy = ScheduledStudy(LocalDate.now().plusDays(1), "Kotlin", 2, 25, 5)
    private val review = ReviewSchedule("Kotlin", LocalDate.now(), 0)
    private val tables = listOf(
        "study_entries", "scheduled_studies", "review_schedules",
        "pending_changes", "sync_entity_versions", "sync_state", "sync_conflicts"
    )

    @Before
    fun setUp() {
        this.context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue("Use a test installation without a signed-in account.",
            AccountSessionStore(this.context).load() == null)
        assumeTrue("Do not interrupt an existing Pomodoro session.",
            PomodoroSessionStore.load(this.context) == null)
        val preferences = this.context.getSharedPreferences(TrialPeriodStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        this.previousTrialStart = if (preferences.contains(TrialPeriodStore.TRIAL_START_KEY)) {
            preferences.getLong(TrialPeriodStore.TRIAL_START_KEY, 0L)
        } else {
            null
        }
        this.studyDatabase = StudyDatabase(this.context)
        this.prepared = true
        assertTrue(preferences.edit().putLong(
            TrialPeriodStore.TRIAL_START_KEY,
            System.currentTimeMillis() - TrialPeriodStore.TRIAL_DURATION_MILLIS - 1_000L
        ).commit())
        this.studyDatabase.replaceStudies(this.installationId, listOf(this.study))
        this.studyDatabase.replaceScheduledStudies(this.installationId, listOf(this.scheduledStudy))
        this.studyDatabase.replaceReviews(this.installationId, listOf(this.review))
        this.studyDatabase.enqueueStudyUpsert(this.installationId, this.study)
        this.studyDatabase.enqueueScheduledStudyUpsert(this.installationId, this.scheduledStudy)
        this.studyDatabase.enqueueReviewUpsert(this.installationId, this.review)
        this.studyDatabase.saveSyncCursor(this.installationId, 17L)
        this.studyDatabase.writableDatabase.execSQL(
            """
                INSERT INTO sync_entity_versions
                (account_id, entity_type, entity_id, server_version, deleted)
                VALUES (?, 'STUDY', ?, 1, 0)
            """.trimIndent(),
            arrayOf(this.installationId, this.study.id)
        )
        this.studyDatabase.recordConflict(this.installationId, PendingSyncConflict(
            entityType = StudyDatabase.STUDY,
            entityId = this.study.id,
            submittedVersion = 0,
            serverVersion = 1,
            serverOperation = StudyDatabase.UPSERT,
            localOperation = StudyDatabase.UPSERT,
            localPayload = null,
            serverPayload = JSONObject().put("description", "Resumo do servidor")
        ))
        PomodoroSessionStore.save(this.context, this.runningPomodoro(), this.installationId)
    }

    @After
    fun tearDown() {

        if (!this.prepared) return

        this.tables.forEach { table ->
            this.studyDatabase.writableDatabase.delete(
                table, "account_id IN (?, ?)", arrayOf(this.installationId, this.accountId)
            )
        }

        PomodoroSessionStore.clear(this.context, this.installationId)
        PomodoroSessionStore.clear(this.context, this.accountId)

        if (AccountSessionStore(this.context).load()?.accountId == this.accountId) {
            AccountSessionStore(this.context).clear()
        }

        val editor = this.context.getSharedPreferences(TrialPeriodStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
        val previousStart = this.previousTrialStart

        if (previousStart == null) {
            editor.remove(TrialPeriodStore.TRIAL_START_KEY)
        } else {
            editor.putLong(TrialPeriodStore.TRIAL_START_KEY, previousStart)
        }

        assertTrue(editor.commit())
        this.studyDatabase.close()
    }

    @Test
    fun expiryPreservesEveryDataTableAndPausesPomodoroWithoutDiscardingProgress() = runBlocking {
        val before = this@TrialExpiryWorkerTest.databaseSnapshot()
        assertTrue(TrialPeriodStore(this@TrialExpiryWorkerTest.context).isExpired())

        assertEquals(ListenableWorker.Result.success(), this@TrialExpiryWorkerTest.expireTrial())
        assertEquals(before, this@TrialExpiryWorkerTest.databaseSnapshot())
        val paused = PomodoroSessionStore.load(
            this@TrialExpiryWorkerTest.context, this@TrialExpiryWorkerTest.installationId
        )!!
        assertFalse(paused.isRunning)
        assertEquals(0L, paused.deadlineElapsedRealtime)
        assertTrue(paused.remainingSeconds in 1..300)
        assertEquals(25, paused.completedStudyMinutes)
        assertEquals(1, paused.completedSessionCount)
        assertEquals(2, paused.currentSession)
        assertEquals(this@TrialExpiryWorkerTest.scheduledStudy.id, paused.scheduledStudyId)
        assertTrue(paused.isReview)
    }

    @Test
    fun expiredDataAndPausedPomodoroCanStillBeLinkedToAnAccount() = runBlocking {
        this@TrialExpiryWorkerTest.expireTrial()
        this@TrialExpiryWorkerTest.studyDatabase.claimDeviceData(
            this@TrialExpiryWorkerTest.installationId, this@TrialExpiryWorkerTest.accountId
        )
        PomodoroSessionStore.claimDeviceSession(
            this@TrialExpiryWorkerTest.context,
            this@TrialExpiryWorkerTest.installationId,
            this@TrialExpiryWorkerTest.accountId
        )

        assertEquals(listOf(this@TrialExpiryWorkerTest.study),
            this@TrialExpiryWorkerTest.studyDatabase.loadStudies(this@TrialExpiryWorkerTest.accountId))
        assertEquals(listOf(this@TrialExpiryWorkerTest.scheduledStudy),
            this@TrialExpiryWorkerTest.studyDatabase.loadScheduledStudies(this@TrialExpiryWorkerTest.accountId))
        val linkedReview = this@TrialExpiryWorkerTest.studyDatabase.loadReviews(this@TrialExpiryWorkerTest.accountId).single()
        assertEquals(this@TrialExpiryWorkerTest.review.subject, linkedReview.subject)
        assertEquals(this@TrialExpiryWorkerTest.review.dueDate, linkedReview.dueDate)
        assertEquals(3, this@TrialExpiryWorkerTest.studyDatabase.pendingChanges(this@TrialExpiryWorkerTest.accountId, 100).size)
        assertTrue(this@TrialExpiryWorkerTest.studyDatabase.loadStudies(this@TrialExpiryWorkerTest.installationId).isEmpty())
        val linkedSession = PomodoroSessionStore.load(
            this@TrialExpiryWorkerTest.context, this@TrialExpiryWorkerTest.accountId
        )
        assertNotNull(linkedSession)
        assertFalse(linkedSession!!.isRunning)
        assertEquals(25, linkedSession.completedStudyMinutes)
    }

    @Test
    fun expiryDoesNotPauseAnAuthenticatedAccountsPomodoro() = runBlocking {
        PomodoroSessionStore.clear(this@TrialExpiryWorkerTest.context, this@TrialExpiryWorkerTest.installationId)
        AccountSessionStore(this@TrialExpiryWorkerTest.context).save(AccountSession(
            accountId = this@TrialExpiryWorkerTest.accountId,
            email = "trial-test@example.invalid",
            accessToken = "test-access-token",
            refreshToken = "test-refresh-token"
        ))
        PomodoroSessionStore.save(
            this@TrialExpiryWorkerTest.context,
            this@TrialExpiryWorkerTest.runningPomodoro(),
            this@TrialExpiryWorkerTest.accountId
        )

        assertEquals(ListenableWorker.Result.success(), this@TrialExpiryWorkerTest.expireTrial())
        assertTrue(PomodoroSessionStore.load(
            this@TrialExpiryWorkerTest.context, this@TrialExpiryWorkerTest.accountId
        )!!.isRunning)
    }

    private suspend fun expireTrial(): ListenableWorker.Result =
        TestListenableWorkerBuilder<TrialExpiryWorker>(this.context)
            .setInputData(TrialExpiryWorker.inputData(this.installationId))
            .build()
            .doWork()

    private fun databaseSnapshot(): Map<String, List<List<String?>>> = this.tables.associateWith { table ->
        this.studyDatabase.readableDatabase.rawQuery(
            "SELECT * FROM $table WHERE account_id = ? ORDER BY rowid", arrayOf(this.installationId)
        ).use { cursor ->
            buildList {

                while (cursor.moveToNext()) {
                    add((0 until cursor.columnCount).map(cursor::getString))
                }

            }
        }
    }

    private fun runningPomodoro() = PomodoroSessionState(
        subject = "Kotlin",
        studyMinutes = 25,
        breakMinutes = 5,
        sessionCount = 4,
        currentSession = 2,
        phase = PomodoroPhase.STUDY,
        remainingSeconds = 300,
        isRunning = true,
        deadlineElapsedRealtime = SystemClock.elapsedRealtime() + 300_000L,
        completedStudyMinutes = 25,
        completedSessionCount = 1,
        isReview = true,
        scheduledStudyId = this.scheduledStudy.id
    )
}
