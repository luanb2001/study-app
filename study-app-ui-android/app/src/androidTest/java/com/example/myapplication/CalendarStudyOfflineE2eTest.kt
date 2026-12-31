package com.example.myapplication

import android.content.Context
import android.icu.text.DateFormat
import android.icu.text.DisplayContext
import android.icu.util.TimeZone
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import java.util.Date
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarStudyOfflineE2eTest : OfflineStudyUiTest() {
    @Test
    fun calendarChangesSurviveFailureRetryAndReopeningOffline() {
        this.assertOfflineAndSignedOut()
        this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit()
        val owner = DeviceIdentityStore(this.context).installationId()
        val today = LocalDate.now()
        val subject = "Calendário offline ${UUID.randomUUID().toString().take(8)}"
        val study = StudyEntry(today.withDayOfMonth(1).minusDays(1), subject, "", 25)
        val review = ReviewSchedule(subject, today.plusDays(2), intervalIndex = 1)
        val targetDate = if (review.dueDate.dayOfMonth == review.dueDate.lengthOfMonth()) {
            review.dueDate.minusDays(1)
        } else {
            review.dueDate.plusDays(1)
        }
        val scheduledSubject = "Agendamento de ${subject.takeLast(8)}"

        StudyDatabase(this.context).use { database ->
            val sqlite = database.writableDatabase
            database.recordStudyAndEnqueue(owner, study, review)
            val initial = database.pendingChanges(owner, 10)

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                this.click(this.context.getString(R.string.nav_calendar))
                this.click(this.context.getString(R.string.schedule_study_short))
                this.setText(this.context.getString(R.string.schedule_subject_prompt), scheduledSubject)
                sqlite.execSQL(
                    "CREATE TRIGGER t14_schedule_failure BEFORE INSERT ON pending_changes " +
                        "WHEN NEW.entity_type='SCHEDULED_STUDY' BEGIN SELECT RAISE(ABORT, 'schedule test'); END"
                )
                try {
                    sqlite.beginTransactionNonExclusive()
                    try {
                        this.click(this.context.getString(R.string.schedule_study), scroll = true)
                        this.awaitVisible(this.context.getString(R.string.study_change_saving), scroll = true)
                    } finally {
                        sqlite.endTransaction()
                    }
                    this.awaitVisible(this.context.getString(R.string.schedule_study_save_error), scroll = true)
                    assertTrue(database.loadScheduledStudies(owner).isEmpty())
                    assertEquals(initial.map { it.changeId }, database.pendingChanges(owner, 10).map { it.changeId })
                    scenario.recreate()
                    this.awaitVisible(this.context.getString(R.string.schedule_study_save_error), scroll = true)
                } finally {
                    sqlite.execSQL("DROP TRIGGER t14_schedule_failure")
                }

                this.click(this.context.getString(R.string.try_again), scroll = true)
                val cancelSchedule = this.context.getString(R.string.cancel_scheduled_study_accessibility, scheduledSubject)
                this.awaitVisible(cancelSchedule, scroll = true)
                val scheduled = database.loadScheduledStudies(owner).single()
                assertEquals(scheduledSubject, scheduled.subject)
                assertEquals(today, scheduled.date)
                assertEquals(4, scheduled.sessionCount)

                this.click(cancelSchedule, scroll = true)
                val beforeCancellation = database.pendingChanges(owner, 10)
                sqlite.execSQL(
                    "CREATE TRIGGER t14_cancel_failure BEFORE INSERT ON pending_changes " +
                        "WHEN NEW.operation='DELETE' BEGIN SELECT RAISE(ABORT, 'cancel test'); END"
                )
                try {
                    this.click(this.context.getString(R.string.cancel_schedule))
                    this.awaitVisible(this.context.getString(R.string.study_change_save_error))
                    assertEquals(listOf(scheduled), database.loadScheduledStudies(owner))
                    assertEquals(beforeCancellation.map { it.changeId }, database.pendingChanges(owner, 10).map { it.changeId })
                } finally {
                    sqlite.execSQL("DROP TRIGGER t14_cancel_failure")
                }
                this.click(this.context.getString(R.string.try_again))
                this.assertPendingCount(4)
                assertTrue(database.loadScheduledStudies(owner).isEmpty())

                this.selectCalendarDate(review.dueDate)
                this.click(this.context.getString(R.string.reschedule_review_accessibility, subject), scroll = true)
                val pickerLocale = this.context.resources.configuration.locales[0]
                // The picker names the days as Android does, which in some languages starts with a capital.
                val dayFormat = DateFormat.getInstanceForSkeleton("yMMMMEEEEd", pickerLocale).apply {
                    timeZone = TimeZone.GMT_ZONE
                    setContext(DisplayContext.CAPITALIZATION_FOR_STANDALONE)
                }
                this.click(dayFormat.format(Date(TimeUnit.DAYS.toMillis(targetDate.toEpochDay()))))
                this.click(this.context.getString(R.string.confirm))
                this.assertPendingCount(5)
                assertEquals(listOf(review.copy(dueDate = targetDate)), database.loadReviews(owner))
            }

            ActivityScenario.launch(MainActivity::class.java).use {
                this.click(this.context.getString(R.string.nav_calendar))
                this.selectCalendarDate(targetDate)
                this.assertOneVisible(this.context.getString(R.string.reschedule_review_accessibility, subject))
                this.selectCalendarDate(study.date, from = targetDate)
                this.click(this.context.getString(R.string.delete_study_accessibility, subject), scroll = true)
                this.click(this.context.getString(R.string.delete))
                this.assertPendingCount(7)
                assertTrue(database.loadStudies(owner).isEmpty())
                assertTrue(database.loadReviews(owner).isEmpty())
            }

            val remaining = database.pendingChanges(owner, 10)
            assertEquals(initial.map { it.changeId }, remaining.take(2).map { it.changeId })
            assertEquals(
                listOf(StudyDatabase.UPSERT, StudyDatabase.DELETE, StudyDatabase.UPSERT,
                    StudyDatabase.DELETE, StudyDatabase.DELETE),
                remaining.drop(2).map { it.operation }
            )
        }
    }
}
