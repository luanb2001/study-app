package com.example.myapplication

import android.accessibilityservice.AccessibilityService
import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookshelfUiTest : OfflineStudyUiTest() {
    private val today = LocalDate.now()

    @Before
    fun setUp() {
        this.assertOfflineAndSignedOut()
        val owner = DeviceIdentityStore(this.context).installationId()
        assertTrue(this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit())
        StudyDatabase(this.context).use { database ->
            database.replaceStudies(owner, listOf(
                StudyEntry(this.today.minusDays(40), "Geografia", "Relevo.", 50, id = "geografia"),
                StudyEntry(this.today.minusDays(3), "Redes", "Camadas.", 100, id = "redes")
            ))
            database.replaceReviews(owner, listOf(ReviewSchedule("Redes", this.today.minusDays(2), 1, id = "redes")))
            database.replaceScheduledStudies(owner, listOf(ScheduledStudy(this.today, "Inglês", 2, 25, 5, id = "ingles")))
        }
    }

    @Test
    fun homeShowsThePendingBookAndKeepsScheduledStudiesAvailable() {
        ActivityScenario.launch(MainActivity::class.java).use {
            this.awaitVisible(this.context.resources.getQuantityString(R.plurals.home_reviews_to_do, 1, 1))
            this.awaitVisible(this.overdue())
            this.awaitVisible(this.context.getString(R.string.book_stage, 2, 4))
            this.awaitVisible("Inglês", scroll = true)
            this.click(this.context.getString(R.string.home_review_subject, "Redes"))
            this.awaitVisible(this.context.getString(R.string.review_mode_title))

            // Home must be usable again after the book opened.
            this.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            this.click(this.context.getString(R.string.home_review_subject, "Redes"))
            this.awaitVisible(this.context.getString(R.string.review_mode_title))
        }
    }

    @Test
    fun shelfFiltersByPeriodSelectsABookAndFindsItBySearch() {
        val geography = this.description("Geografia", "50 min", this.context.getString(R.string.review_status_none))
        val networks = this.description("Redes", "1 h 40 min", this.overdue())

        ActivityScenario.launch(MainActivity::class.java).use {
            this.click(this.context.getString(R.string.nav_subjects))
            this.awaitVisible(geography)
            this.click(networks)
            this.click(this.context.getString(R.string.open_subject, "Redes"))
            this.awaitVisible(this.context.getString(R.string.subject_history_title))
            this.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            this.awaitVisible(networks)

            this.click(this.context.getString(R.string.shelf_period_week))
            this.awaitVisible(networks)
            this.assertNotVisible(geography)
            this.click(this.context.getString(R.string.shelf_show_all))
            this.awaitVisible(geography)

            this.click(this.context.getString(R.string.shelf_search))
            this.setText(this.context.getString(R.string.subject_search_hint), "geo")
            this.click("Geografia")
            this.awaitVisible(this.context.getString(R.string.subject_history_title))
        }
    }

    private fun overdue() = this.context.resources.getQuantityString(R.plurals.review_status_overdue, 2, 2)

    private fun description(subject: String, time: String, status: String) =
        "$subject. ${this.context.getString(R.string.shelf_book_summary, time, status)}"
}
