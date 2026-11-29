package com.example.myapplication

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.account.data.local.TrialPeriodStore
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.PendingSyncChange
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManualStudyOfflineE2eTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = this.instrumentation.targetContext
    private val uiAutomation = this.instrumentation.uiAutomation
    private val locale = Locale.forLanguageTag("pt-BR")

    @Test
    fun manualStudyAndNextDayReviewSurviveReopeningOffline() {
        this.assertOfflineAndSignedOut()
        assertNull("Use uma instalação sem sessão Pomodoro.", PomodoroSessionStore.load(this.context))
        val preferences = this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertFalse("Use uma instalação descartável com o tutorial inicial.",
            preferences.getBoolean("has_completed_onboarding", false))
        val trialPreferences = this.context.getSharedPreferences(TrialPeriodStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertFalse("Use uma instalação com trial novo.",
            trialPreferences.contains(TrialPeriodStore.TRIAL_START_KEY))

        val installationId = DeviceIdentityStore(this.context).installationId()
        assertEquals(PersistedStudy(emptyList(), emptyList(), emptyList()), this.readStorage(installationId))

        val subject = "Estudo offline ${UUID.randomUUID().toString().take(8)}"
        val summary = "Resumo do registro manual offline"
        val studyDate = ActivityScenario.launch(MainActivity::class.java).use {
            this.click(this.context.getString(R.string.onboarding_skip))
            this.click(this.context.getString(R.string.nav_subjects))
            this.click(this.context.getString(R.string.register_study))
            this.awaitVisible(this.context.getString(R.string.register_studied_title))
            val date = LocalDate.now()
            this.setText(this.context.getString(R.string.study_prompt), subject)
            this.setText(this.context.getString(R.string.study_summary), summary)
            this.setText(this.context.getString(R.string.total_study_duration), "25", scroll = true)
            this.click(this.context.getString(R.string.register_study), scroll = true)
            this.awaitVisible(this.context.getString(R.string.subject_search_hint))
            date
        }

        val dueDate = studyDate.plusDays(1)
        val saved = this.readStorage(installationId)
        this.assertStoredStudy(saved, studyDate, dueDate, subject, summary)

        ActivityScenario.launch(MainActivity::class.java).use {
            this.assertHistory(studyDate, subject, summary)
            this.assertCalendarReview(dueDate, subject)
        }

        this.assertOfflineAndSignedOut()
        val reopened = this.readStorage(installationId)
        this.assertStoredStudy(reopened, studyDate, dueDate, subject, summary)
        assertEquals(saved.studies, reopened.studies)
        assertEquals(saved.reviews, reopened.reviews)
        assertEquals(saved.changes.map { it.changeId }.toSet(), reopened.changes.map { it.changeId }.toSet())
    }

    private fun assertOfflineAndSignedOut() {
        val connectivityManager = this.context.getSystemService(ConnectivityManager::class.java)
        assertNull("Desative a rede no emulador descartável antes de executar.", connectivityManager.activeNetwork)
        assertNull("Use uma instalação sem conta autenticada.", AccountSessionStore(this.context).load())
    }

    private fun assertHistory(studyDate: LocalDate, subject: String, summary: String) {
        this.click(this.context.getString(R.string.nav_subjects))
        this.setText(this.context.getString(R.string.subject_search_hint), subject)
        this.click(this.context.getString(R.string.open_subject, subject), scroll = true)
        this.awaitVisible(this.context.getString(R.string.subject_history_title))
        this.awaitVisible(summary)
        val historyDate = studyDate.format(DateTimeFormatter.ofPattern("dd 'de' MMMM 'de' yyyy", this.locale))
        this.awaitVisible(historyDate)
        this.awaitVisible(this.context.resources.getQuantityString(R.plurals.study_entry_sessions_and_duration, 1, 1, 25))
        this.assertOneVisible(this.context.getString(R.string.delete_study_accessibility, subject))
    }

    private fun assertCalendarReview(dueDate: LocalDate, subject: String) {
        this.click(this.context.getString(R.string.nav_calendar))

        if (YearMonth.from(dueDate) != YearMonth.now()) {
            this.click(this.context.getString(R.string.calendar_next_month))
        }

        this.click(dueDate.dayOfMonth.toString(), scroll = true)
        val formattedDate = dueDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", this.locale))
        this.awaitVisible(this.context.getString(R.string.calendar_selected_day, formattedDate), scroll = true)
        this.assertOneVisible(this.context.getString(R.string.reschedule_review_accessibility, subject))
    }

    private fun assertStoredStudy(
        persisted: PersistedStudy,
        date: LocalDate,
        dueDate: LocalDate,
        subject: String,
        summary: String
    ) {
        assertEquals("Estudos locais", 1, persisted.studies.size)
        val study = persisted.studies.single()
        assertTrue(study.id.isNotBlank())
        assertEquals(StudyEntry(date, subject, summary, durationMinutes = 25, sessionCount = 1, id = study.id), study)

        assertEquals("Revisões locais", 1, persisted.reviews.size)
        val review = persisted.reviews.single()
        assertTrue(review.id.isNotBlank())
        assertEquals(ReviewSchedule(subject, dueDate, intervalIndex = 0, id = review.id), review)

        assertEquals("Eventos pendentes no trial", 2, persisted.changes.size)
        assertEquals(
            setOf(StudyDatabase.STUDY to study.id, StudyDatabase.REVIEW to review.id),
            persisted.changes.map { it.entityType to it.entityId }.toSet()
        )

        persisted.changes.forEach { change ->
            assertEquals(StudyDatabase.UPSERT, change.operation)
            assertEquals(0L, change.baseVersion)
            val payload = requireNotNull(change.payload) { "Evento sem conteúdo para ${change.entityType}" }
            assertEquals(subject, payload.getString("subject"))

            if (change.entityType == StudyDatabase.STUDY) {
                assertEquals(date.toString(), payload.getString("date"))
                assertEquals(summary, payload.getString("description"))
                assertEquals(25, payload.getInt("durationMinutes"))
                assertEquals(1, payload.getInt("sessionCount"))
            } else {
                assertEquals(review.id, payload.getString("id"))
                assertEquals(dueDate.toString(), payload.getString("dueDate"))
                assertEquals(0, payload.getInt("intervalIndex"))
            }

        }
    }

    private fun readStorage(accountId: String): PersistedStudy = StudyDatabase(this.context).use { studyDatabase ->
        PersistedStudy(
            studyDatabase.loadStudies(accountId),
            studyDatabase.loadReviews(accountId),
            studyDatabase.pendingChanges(accountId, limit = 3)
        )
    }

    private fun click(label: String, scroll: Boolean = false) {
        val action = AccessibilityAction.ACTION_CLICK
        val node = this.awaitNode(label, scroll) { it.supports(action) && it.isEnabled }
        assertTrue("Não foi possível clicar em '$label'.", node.performAction(action.id))
    }

    private fun setText(label: String, value: String, scroll: Boolean = false) {
        val action = AccessibilityAction.ACTION_SET_TEXT
        val node = this.awaitNode(label, scroll) { it.supports(action) && it.isEnabled }
        val arguments = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        assertTrue("Não foi possível preencher '$label'.", node.performAction(action.id, arguments))
    }

    private fun awaitVisible(label: String, scroll: Boolean = false) {
        this.awaitNode(label, scroll) { true }
    }

    private fun assertOneVisible(label: String) {
        this.awaitVisible(label, scroll = true)
        assertEquals("Ocorrências de '$label'", 1, this.visibleNodes().count { it.matches(label) })
    }

    private fun awaitNode(
        label: String,
        scroll: Boolean,
        matchesAction: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo {
        val deadline = SystemClock.elapsedRealtime() + 5_000L

        do {
            val nodes = this.visibleNodes()
            val node = nodes.asSequence()
                .filter { it.matches(label) }
                .flatMap { generateSequence(it) { ancestor -> ancestor.parent } }
                .firstOrNull(matchesAction)

            if (node != null) return node

            if (scroll) {
                val action = AccessibilityAction.ACTION_SCROLL_FORWARD
                nodes.firstOrNull { it.supports(action) }?.performAction(action.id)
            }

            SystemClock.sleep(if (scroll) 300L else 50L)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("Controle '$label' indisponível. Visíveis: " +
            this.visibleNodes().mapNotNull { it.text ?: it.contentDescription })
    }

    private fun visibleNodes(): List<AccessibilityNodeInfo> {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            this.uiAutomation.clearCache()
        }

        return this.uiAutomation.rootInActiveWindow
            ?.let { root -> this.descendants(root).filter { it.isVisibleToUser }.toList() }
            .orEmpty()
    }

    private fun descendants(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        yield(node)

        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { yieldAll(this@ManualStudyOfflineE2eTest.descendants(it)) }
        }

    }

    private fun AccessibilityNodeInfo.matches(label: String): Boolean =
        this.text?.toString() == label || this.contentDescription?.toString() == label

    private fun AccessibilityNodeInfo.supports(action: AccessibilityAction): Boolean = action in this.actionList

    private data class PersistedStudy(
        val studies: List<StudyEntry>,
        val reviews: List<ReviewSchedule>,
        val changes: List<PendingSyncChange>
    )
}
