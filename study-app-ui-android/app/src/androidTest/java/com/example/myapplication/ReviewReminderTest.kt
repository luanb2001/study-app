package com.example.myapplication

import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.reminder.ReviewReminderReceiver
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import java.time.LocalDate
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewReminderTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = this.instrumentation.targetContext
    private val accountId = UUID.randomUUID().toString()
    private val sessionStore = AccountSessionStore(this.context)
    private val notifications = this.context.getSystemService(NotificationManager::class.java)
    private var prepared = false

    @Before
    fun setUp() {
        assumeTrue("Use a test installation without a signed-in account.", this.sessionStore.load() == null)
        this.prepared = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            this.instrumentation.uiAutomation.grantRuntimePermission(
                this.context.packageName, android.Manifest.permission.POST_NOTIFICATIONS
            )
        }

        ReviewReminderReceiver.cancelNotification(this.context)
        this.sessionStore.save(AccountSession(this.accountId, "reminder@example.invalid", "test-access", ""))
    }

    @After
    fun tearDown() {

        if (!this.prepared) return

        ReviewReminderReceiver.cancelNotification(this.context)
        StudyDatabase(this.context).use { it.deleteAccountData(this.accountId) }
        this.sessionStore.clear()
    }

    @Test
    fun theAlarmNotifiesWhatIsDueAndKeepsTheSharedDatabaseOpen() {
        val shared = StudyDatabase.shared(this.context)
        shared.replaceReviews(this.accountId, listOf(ReviewSchedule("Física", LocalDate.now(), 0)))

        repeat(2) {
            this.context.sendBroadcast(Intent(this.context, ReviewReminderReceiver::class.java))
            this.awaitReminder()
            ReviewReminderReceiver.cancelNotification(this.context)
            SystemClock.sleep(500L)
        }

        assertSame(shared, StudyDatabase.shared(this.context))
        assertTrue(shared.writableDatabase.isOpen)
        assertEquals("Física", shared.loadReviews(this.accountId).single().subject)
    }

    private fun awaitReminder() {
        val title = this.context.getString(R.string.review_reminder_title)
        val deadline = SystemClock.elapsedRealtime() + 15_000L

        while (SystemClock.elapsedRealtime() < deadline) {

            if (this.notifications.activeNotifications.any {
                    it.notification.extras.getString("android.title") == title
                }) return

            SystemClock.sleep(200L)
        }

        error("The reminder was not shown.")
    }
}
