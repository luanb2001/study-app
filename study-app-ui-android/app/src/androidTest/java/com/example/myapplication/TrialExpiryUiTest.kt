package com.example.myapplication

import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.account.data.local.TrialPeriodStore
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.data.service.PomodoroNotificationService
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrialExpiryUiTest {
    private lateinit var context: Context
    private lateinit var installationId: String
    private lateinit var studyDatabase: StudyDatabase
    private var previousTrialStart: Long? = null
    private var previousOnboarding: Boolean? = null
    private var prepared = false
    private var activityScenario: ActivityScenario<MainActivity>? = null
    private val tables = listOf(
        "study_entries", "scheduled_studies", "review_schedules", "pending_changes",
        "sync_entity_versions", "sync_state", "sync_conflicts"
    )

    @Before
    fun setUp() {
        this.context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue("Use an emulator without an account or Pomodoro.",
            AccountSessionStore(this.context).load() == null && PomodoroSessionStore.load(this.context) == null)
        this.installationId = DeviceIdentityStore(this.context).installationId()
        this.studyDatabase = StudyDatabase(this.context)
        assumeTrue("Use a test installation without existing local records.", this.databaseSnapshot().values.all { it.isEmpty() })
        val trialPreferences = this.context.getSharedPreferences(TrialPeriodStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        this.previousTrialStart = if (trialPreferences.contains(TrialPeriodStore.TRIAL_START_KEY)) {
            trialPreferences.getLong(TrialPeriodStore.TRIAL_START_KEY, 0L)
        } else {
            null
        }
        val appPreferences = this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
        this.previousOnboarding = if (appPreferences.contains("has_completed_onboarding")) {
            appPreferences.getBoolean("has_completed_onboarding", false)
        } else {
            null
        }
        this.prepared = true
        assertTrue(appPreferences.edit().putBoolean("has_completed_onboarding", true).commit())
        val date = LocalDate.now()
        this.studyDatabase.recordStudyAndEnqueue(
            this.installationId, StudyEntry(date, "E01 UI", "Preservar", 25),
            ReviewSchedule("E01 UI", date.plusDays(1), 0)
        )
        this.studyDatabase.scheduleStudyAndEnqueue(this.installationId, ScheduledStudy(date, "E01 UI", 4, 25, 5))
        PomodoroSessionStore.save(this.context, PomodoroSessionState(
            subject = "E01 UI", studyMinutes = 25, breakMinutes = 5, sessionCount = 4,
            currentSession = 2, phase = PomodoroPhase.STUDY, remainingSeconds = 300,
            isRunning = true, deadlineElapsedRealtime = SystemClock.elapsedRealtime() + 300_000L,
            completedStudyMinutes = 25, completedSessionCount = 1, isReview = true, scheduledStudyId = "e01-ui"
        ), this.installationId)
    }

    @After
    fun tearDown() {

        if (!this.prepared) {

            if (this::studyDatabase.isInitialized) {
                this.studyDatabase.close()
            }

            return
        }

        this.activityScenario?.close()
        PomodoroNotificationService.stop(this.context)
        WorkManager.getInstance(this.context).cancelUniqueWork("study-trial-expiry").result.get()

        this.tables.forEach { table ->
            this.studyDatabase.writableDatabase.delete(table, "account_id = ?", arrayOf(this.installationId))
        }

        PomodoroSessionStore.clear(this.context, this.installationId)
        val trialEditor = this.context.getSharedPreferences(TrialPeriodStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
        this.previousTrialStart?.let { trialEditor.putLong(TrialPeriodStore.TRIAL_START_KEY, it) }
            ?: trialEditor.remove(TrialPeriodStore.TRIAL_START_KEY)
        assertTrue(trialEditor.commit())
        val appEditor = this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
        this.previousOnboarding?.let { appEditor.putBoolean("has_completed_onboarding", it) }
            ?: appEditor.remove("has_completed_onboarding")
        assertTrue(appEditor.commit())
        this.studyDatabase.close()
    }

    @Test
    fun openingAfterExpiryPreservesDataPausesPomodoroAndShowsMandatoryAccountScreen() {
        val before = this.databaseSnapshot()
        this.setDeadline(System.currentTimeMillis() - 1_000L)
        this.openApp()
        this.assertExpiredAndPreserved(before)
    }

    @Test
    fun expiryDuringUseStopsRunningServiceAndPreservesDataAndProgress() {
        val before = this.databaseSnapshot()
        this.setDeadline(System.currentTimeMillis() + 10_000L)
        this.openApp()
        assertFalse(this.hasText(this.context.getString(R.string.trial_expired_preserved)))
        this.activityScenario!!.onActivity { PomodoroNotificationService.restoreIfActive(this.context) }
        this.waitUntil(5_000L) { this.isPomodoroServiceRunning() }
        this.assertExpiredAndPreserved(before)
        this.waitUntil(5_000L) { !this.isPomodoroServiceRunning() }
    }

    private fun openApp() {
        this.activityScenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun setDeadline(deadline: Long) {
        assertTrue(this.context.getSharedPreferences(TrialPeriodStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putLong(TrialPeriodStore.TRIAL_START_KEY, deadline - TrialPeriodStore.TRIAL_DURATION_MILLIS).commit())
    }

    private fun assertExpiredAndPreserved(before: Map<String, List<List<String?>>>) {
        val message = this.context.getString(R.string.trial_expired_preserved)
        this.waitUntil(20_000L) { this.hasText(message) }
        assertFalse(this.hasText(this.context.getString(R.string.account_continue_without_account)))
        assertEquals(before, this.databaseSnapshot())
        val session = PomodoroSessionStore.load(this.context, this.installationId)!!
        assertFalse(session.isRunning)
        assertEquals(0L, session.deadlineElapsedRealtime)
        assertEquals(25, session.completedStudyMinutes)
        assertEquals(1, session.completedSessionCount)
        assertEquals("e01-ui", session.scheduledStudyId)
        assertTrue(session.remainingSeconds in 1..300)
    }

    private fun waitUntil(timeoutMillis: Long, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMillis

        while (!condition()) {
            assertTrue("Condition not met within $timeoutMillis ms", SystemClock.elapsedRealtime() < deadline)
            SystemClock.sleep(50L)
        }

    }

    private fun hasText(text: String): Boolean {
        val root = InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow ?: return false
        return this.hasText(root, text)
    }

    private fun hasText(node: AccessibilityNodeInfo, text: String): Boolean {

        if (node.text?.contains(text) == true) return true

        return (0 until node.childCount).any { index ->
            node.getChild(index)?.let { this.hasText(it, text) } == true
        }
    }

    @Suppress("DEPRECATION")
    private fun isPomodoroServiceRunning(): Boolean =
        this.context.getSystemService(ActivityManager::class.java).getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == PomodoroNotificationService::class.java.name }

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
}
