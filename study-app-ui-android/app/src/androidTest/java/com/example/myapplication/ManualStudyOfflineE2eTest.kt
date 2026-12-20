package com.example.myapplication

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.account.data.local.TrialPeriodStore
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.PendingSyncChange
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManualStudyOfflineE2eTest : OfflineStudyUiTest() {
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
        val studyDate = ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            this.click(this.context.getString(R.string.onboarding_skip))
            this.click(this.context.getString(R.string.nav_subjects))
            this.click(this.context.getString(R.string.register_study))
            this.awaitVisible(this.context.getString(R.string.register_studied_title))
            val date = LocalDate.now()
            this.setText(this.context.getString(R.string.study_prompt), subject)
            this.setText(this.context.getString(R.string.study_summary), summary)
            this.setText(this.context.getString(R.string.total_study_duration), "25", scroll = true)
            StudyDatabase(this.context).use { database ->
                database.writableDatabase.execSQL(
                    "CREATE TRIGGER t14_fail_review BEFORE INSERT ON review_schedules " +
                        "BEGIN SELECT RAISE(ABORT, 'manual save test'); END"
                )
                try {
                    // Another writer owns the database until the form shows progress.
                    val sqlite = database.writableDatabase
                    sqlite.beginTransactionNonExclusive()
                    try {
                        this.click(this.context.getString(R.string.register_study), scroll = true)
                        this.awaitVisible(this.context.getString(R.string.register_study_saving), scroll = true)
                    } finally {
                        sqlite.endTransaction()
                    }

                    val saveError = this.context.getString(R.string.register_study_save_error)
                    this.awaitVisible(saveError, scroll = true)
                    assertEquals(PersistedStudy(emptyList(), emptyList(), emptyList()), this.readStorage(installationId))
                    scenario.recreate()
                    this.awaitVisible(saveError, scroll = true)
                } finally {
                    database.writableDatabase.execSQL("DROP TRIGGER t14_fail_review")
                }
            }

            this.click(this.context.getString(R.string.try_again), scroll = true)
            this.awaitVisible(this.context.getString(R.string.shelf_title))
            this.assertPendingCount()
            date
        }

        val dueDate = studyDate.plusDays(1)
        val saved = this.readStorage(installationId)
        this.assertStoredStudy(saved, studyDate, dueDate, subject, summary)

        ActivityScenario.launch(MainActivity::class.java).use {
            this.assertPendingCount()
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

    private fun assertHistory(studyDate: LocalDate, subject: String, summary: String) {
        this.click(this.context.getString(R.string.nav_subjects))
        this.click(this.context.getString(R.string.shelf_search))
        // With the whole name, the search field itself would also match the subject clicked below.
        this.setText(this.context.getString(R.string.subject_search_hint), subject.dropLast(1))
        this.click(subject, scroll = true)
        this.awaitVisible(this.context.getString(R.string.subject_history_title))
        this.awaitVisible(summary)
        val historyDate = studyDate.format(DateTimeFormatter.ofPattern("dd 'de' MMMM 'de' yyyy", this.locale))
        this.awaitVisible(historyDate)
        this.awaitVisible(this.context.resources.getQuantityString(R.plurals.study_entry_sessions_and_duration, 1, 1, 25))
        this.assertOneVisible(this.context.getString(R.string.delete_study_accessibility, subject))
    }

    private fun assertCalendarReview(dueDate: LocalDate, subject: String) {
        this.click(this.context.getString(R.string.nav_calendar))

        this.selectCalendarDate(dueDate)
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

    private data class PersistedStudy(
        val studies: List<StudyEntry>,
        val reviews: List<ReviewSchedule>,
        val changes: List<PendingSyncChange>
    )
}
