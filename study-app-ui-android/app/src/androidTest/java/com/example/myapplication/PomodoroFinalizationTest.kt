package com.example.myapplication

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PomodoroFinalizationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = this.instrumentation.targetContext
    private val uiAutomation = this.instrumentation.uiAutomation
    private val ownerId = DeviceIdentityStore(this.context).installationId()
    private val scheduled = ScheduledStudy(LocalDate.now(), "Pomodoro T03", 2, 25, 5)

    @Test
    fun scheduledPomodoroSurvivesWriteAndRemovalFailuresAndCompletesOnlyOnce() {
        assertNull(PomodoroSessionStore.load(this.context))
        val appPreferences = this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(appPreferences.edit().putBoolean("has_completed_onboarding", true).commit())

        StudyDatabase(this.context).use { studyDatabase ->
            assertTrue(studyDatabase.loadStudies(this.ownerId).isEmpty())
            assertTrue(studyDatabase.loadScheduledStudies(this.ownerId).isEmpty())
            studyDatabase.scheduleStudyAndEnqueue(this.ownerId, this.scheduled)
            val originalEvents = studyDatabase.pendingChanges(this.ownerId, 10).map { it.changeId }

            val completed = ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                this.click(this.scheduled.subject)
                // Home also has a button with the same label as the timer.
                this.awaitVisible(this.context.getString(R.string.reset))
                this.click(R.string.start)
                scenario.onActivity {
                    val started = requireNotNull(PomodoroSessionStore.load(this.context))
                    assertEquals(this.scheduled.id, started.scheduledStudyId)
                    // Restore a timer saved before study IDs existed and advance through both periods.
                    PomodoroSessionStore.save(
                        this.context,
                        started.copy(
                            deadlineElapsedRealtime = SystemClock.elapsedRealtime() - 31 * 60_000L,
                            studyEntryId = ""
                        )
                    )
                }
                this.waitUntil {
                    PomodoroSessionStore.load(this.context)?.phase == PomodoroPhase.COMPLETED
                }
                val session = requireNotNull(PomodoroSessionStore.load(this.context))
                this.assertRecovered(session)
                studyDatabase.writableDatabase.execSQL(
                    "CREATE TRIGGER t03_failure BEFORE INSERT ON study_entries " +
                        "BEGIN SELECT RAISE(ABORT, 'T03 study write failure'); END"
                )
                val sqlite = studyDatabase.writableDatabase
                sqlite.beginTransactionNonExclusive()
                try {
                    this.click(R.string.finish_study)
                    this.awaitVisible(this.context.getString(R.string.register_study_saving))
                } finally {
                    sqlite.endTransaction()
                }
                this.awaitVisible(this.context.getString(R.string.pomodoro_save_failed))
                val pending = requireNotNull(PomodoroSessionStore.load(this.context))
                assertTrue(pending.studyEntryId.isNotEmpty())
                assertEquals(session.copy(studyEntryId = pending.studyEntryId), pending)
                scenario.recreate()
                this.awaitVisible(this.context.getString(R.string.pomodoro_save_failed))
                this.assertRecovered(pending)
                this.assertNoPartialWrites(studyDatabase, originalEvents)
                pending
            }

            ActivityScenario.launch(MainActivity::class.java).use {
                this.click(R.string.active_session_title)
                this.assertRecovered(completed)
                studyDatabase.writableDatabase.execSQL("DROP TRIGGER t03_failure")
                studyDatabase.writableDatabase.execSQL(
                    "CREATE TRIGGER t03_failure BEFORE DELETE ON scheduled_studies " +
                        "BEGIN SELECT RAISE(ABORT, 'T03 scheduled study removal failure'); END"
                )
                this.click(R.string.finish_study)
                this.awaitVisible(this.context.getString(R.string.pomodoro_save_failed))
                this.assertRecovered(completed)
                this.assertNoPartialWrites(studyDatabase, originalEvents)
            }

            studyDatabase.writableDatabase.execSQL("DROP TRIGGER t03_failure")
            ActivityScenario.launch(MainActivity::class.java).use {
                this.click(R.string.active_session_title)
                this.assertRecovered(completed)
                this.click(R.string.finish_study)
                this.awaitVisible(this.context.getString(R.string.schedule_study))
                assertNull(PomodoroSessionStore.load(this.context))
            }

            val study = studyDatabase.loadStudies(this.ownerId).single()
            assertEquals(completed.studyEntryId, study.id)
            assertEquals(this.scheduled.subject, study.subject)
            assertEquals(50, study.durationMinutes)
            assertEquals(2, study.sessionCount)
            val review = studyDatabase.loadReviews(this.ownerId).single()
            assertTrue(studyDatabase.loadScheduledStudies(this.ownerId).isEmpty())
            val events = studyDatabase.pendingChanges(this.ownerId, 10)
            assertEquals(originalEvents, events.take(1).map { it.changeId })
            assertEquals(
                listOf(
                    Triple(StudyDatabase.STUDY, study.id, StudyDatabase.UPSERT),
                    Triple(StudyDatabase.REVIEW, review.id, StudyDatabase.UPSERT),
                    Triple(StudyDatabase.SCHEDULED_STUDY, this.scheduled.id, StudyDatabase.DELETE)
                ),
                events.drop(1).map { Triple(it.entityType, it.entityId, it.operation) }
            )

            // Simulate reopening after the database commit but before clearing the timer.
            PomodoroSessionStore.save(this.context, completed)
            ActivityScenario.launch(MainActivity::class.java).use {
                this.click(R.string.active_session_title)
                this.assertRecovered(completed)
                this.click(R.string.finish_study)
                this.awaitVisible(this.context.getString(R.string.schedule_study))
                assertNull(PomodoroSessionStore.load(this.context))
            }
            assertEquals(listOf(study), studyDatabase.loadStudies(this.ownerId))
            assertEquals(listOf(review), studyDatabase.loadReviews(this.ownerId))
            assertTrue(studyDatabase.loadScheduledStudies(this.ownerId).isEmpty())
            assertEquals(events.map { it.changeId }, studyDatabase.pendingChanges(this.ownerId, 10).map { it.changeId })
        }
    }

    private fun assertRecovered(expected: PomodoroSessionState) {
        val restored = requireNotNull(PomodoroSessionStore.load(this.context))
        assertEquals(expected, restored)
        assertEquals(50, restored.completedStudyMinutes)
        assertEquals(2, restored.completedSessionCount)
        assertEquals(this.scheduled.id, restored.scheduledStudyId)
        this.awaitVisible(this.context.getString(R.string.study_finished_duration, 50))
    }

    private fun assertNoPartialWrites(studyDatabase: StudyDatabase, originalEvents: List<String>) {
        assertEquals(listOf(this.scheduled), studyDatabase.loadScheduledStudies(this.ownerId))
        assertTrue(studyDatabase.loadStudies(this.ownerId).isEmpty())
        assertTrue(studyDatabase.loadReviews(this.ownerId).isEmpty())
        assertEquals(originalEvents, studyDatabase.pendingChanges(this.ownerId, 10).map { it.changeId })
    }

    private fun click(resource: Int) = this.click(this.context.getString(resource))

    private fun click(label: String) {
        val click = AccessibilityAction.ACTION_CLICK
        val node = this.awaitNode(label) { it.isEnabled && click in it.actionList }
        assertTrue(node.performAction(click.id))
    }

    private fun awaitVisible(label: String) {
        this.awaitNode(label) { true }
    }

    private fun awaitNode(
        label: String,
        matchesAction: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo {
        val deadline = SystemClock.elapsedRealtime() + 10_000L

        do {
            val nodes = this.visibleNodes()
            val node = nodes.asSequence()
                .filter { it.text?.toString() == label || it.contentDescription?.toString() == label }
                .flatMap { generateSequence(it) { ancestor -> ancestor.parent } }
                .firstOrNull(matchesAction)

            if (node != null) return node

            val scroll = AccessibilityAction.ACTION_SCROLL_FORWARD
            nodes.firstOrNull { scroll in it.actionList }?.performAction(scroll.id)
            SystemClock.sleep(200L)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("Controle '$label' indisponível. Visíveis: " + this.visibleNodes().mapNotNull { it.text ?: it.contentDescription })
    }

    private fun visibleNodes(): List<AccessibilityNodeInfo> {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            this.uiAutomation.clearCache()
        }

        return this.uiAutomation.rootInActiveWindow?.let {
            this.descendants(it).filter { node -> node.isVisibleToUser }.toList()
        }.orEmpty()
    }

    private fun descendants(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        yield(node)

        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { yieldAll(this@PomodoroFinalizationTest.descendants(it)) }
        }

    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 5_000L

        while (!condition()) {
            assertTrue("O temporizador não concluiu a sessão.", SystemClock.elapsedRealtime() < deadline)
            SystemClock.sleep(50L)
        }

    }
}
