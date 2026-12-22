package com.example.myapplication

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountAccessOfflineTest : OfflineStudyUiTest() {
    private val sessionStore = AccountSessionStore(this.context)

    @Test
    fun retryReadsTheLoginRequirementBeforeShowingStudies() {
        this.assertOfflineAndSignedOut()
        val preferences = this.context.getSharedPreferences("study_app_account_session", Context.MODE_PRIVATE)
        assertTrue(preferences.edit().putString("login_required", "invalid").commit())

        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                this.awaitVisible(this.context.getString(R.string.account_load_error))
                assertTrue(preferences.edit().putBoolean("login_required", true).commit())
                this.click(this.context.getString(R.string.try_again))
                this.awaitVisible(this.context.getString(R.string.account_login_required))
            }
        } finally {
            preferences.edit().remove("login_required").commit()
        }
    }

    @Test
    fun switchingOwnerAndRetryingLogoutKeepStudiesAndPendingChangesIsolated() {
        this.assertOfflineAndSignedOut()
        val owner = DeviceIdentityStore(this.context).installationId()
        val first = this.localSession()
        val second = this.localSession()
        val trialStudy = StudyEntry(LocalDate.now(), "História do trial", "Resumo do trial", 20)
        val secondStudy = trialStudy.copy(id = UUID.randomUUID().toString(), subject = "Biologia")
        val appPreferences = this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(appPreferences.edit().putBoolean("has_completed_onboarding", true).commit())

        StudyDatabase(this.context).use { database ->
            assertTrue("Use uma instalação de teste sem estudos locais.", database.loadStudies(owner).isEmpty())
            database.recordStudyAndEnqueue(owner, trialStudy, ReviewSchedule(trialStudy.subject, trialStudy.date, 0))
            database.recordStudyAndEnqueue(second.accountId, secondStudy, ReviewSchedule(secondStudy.subject, secondStudy.date, 0))

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                this.assertPendingCount()
                this.sessionStore.save(first)
                this.awaitVisible(this.context.resources.getQuantityString(R.plurals.sync_pending, 2, 2))
                this.click(this.context.getString(R.string.nav_subjects))
                this.click(this.context.getString(R.string.shelf_period_week))
                this.click(this.bookDescription(trialStudy), scroll = true)
                this.click(this.context.getString(R.string.open_subject, trialStudy.subject))
                this.awaitVisible(trialStudy.description)
                val firstQueue = database.pendingChanges(first.accountId, 10).map { it.changeId }
                assertEquals(2, firstQueue.size)
                assertTrue(database.pendingChanges(owner, 10).isEmpty())

                requireNotNull(this.sessionStore.ifCurrent(first) {
                    scenario.recreate()
                    this.awaitVisible(this.context.getString(R.string.account_loading))
                    this.assertNotVisible(trialStudy.description)
                })
                this.awaitVisible(trialStudy.description)

                this.sessionStore.save(second)
                this.awaitVisible(this.context.getString(R.string.schedule_study))
                this.click(this.context.getString(R.string.nav_subjects))
                this.click(this.context.getString(R.string.shelf_period_week))
                this.awaitVisible(this.bookDescription(secondStudy), scroll = true)
                this.assertNotVisible(this.bookDescription(trialStudy))
                this.click(this.context.getString(R.string.nav_profile))
                this.click(this.context.getString(R.string.profile_settings))
                this.awaitVisible(this.context.getString(R.string.account_signed_in_as, second.email))
                val secondQueue = database.pendingChanges(second.accountId, 10).map { it.changeId }
                assertEquals(2, secondQueue.size)

                // Rotate the session after the tap and before the guarded logout can obtain the storage lock.
                val rotated = second.copy(accessToken = UUID.randomUUID().toString())
                requireNotNull(this.sessionStore.ifCurrent(second) {
                    this.click(this.context.getString(R.string.account_sign_out))
                    this.click(this.context.getString(R.string.account_sign_out_confirm))
                    this.awaitVisible(this.context.getString(R.string.account_signing_out))
                    this.sessionStore.save(rotated)
                })
                this.awaitVisible(this.context.getString(R.string.account_sign_out_error))
                assertEquals(rotated, this.sessionStore.load())
                scenario.recreate()
                this.awaitVisible(this.context.getString(R.string.account_sign_out_error))
                this.click(this.context.getString(R.string.try_again))
                this.awaitVisible(this.context.getString(R.string.schedule_study))
                this.click(this.context.getString(R.string.nav_profile))
                this.awaitVisible(this.context.getString(R.string.trial_account_title))
                scenario.recreate()
                this.awaitVisible(this.context.getString(R.string.trial_account_title))

                assertNull(this.sessionStore.load())
                assertTrue(database.loadStudies(owner).isEmpty())
                assertEquals(listOf(trialStudy), database.loadStudies(first.accountId))
                assertEquals(listOf(secondStudy), database.loadStudies(second.accountId))
                assertEquals(firstQueue, database.pendingChanges(first.accountId, 10).map { it.changeId })
                assertEquals(secondQueue, database.pendingChanges(second.accountId, 10).map { it.changeId })
            }
        }
    }

    /** A book on the shelf whose first review is due today. */
    private fun bookDescription(study: StudyEntry): String {
        val time = this.context.getString(R.string.study_time_minutes, study.durationMinutes)
        val status = this.context.resources.getQuantityString(R.plurals.review_status_today, 1, 1)

        return "${study.subject}. ${this.context.getString(R.string.shelf_book_summary, time, status)}"
    }

    private fun localSession(): AccountSession {
        val id = UUID.randomUUID().toString()
        return AccountSession(id, "$id@example.test", "local-access", "local-refresh-$id")
    }
}
