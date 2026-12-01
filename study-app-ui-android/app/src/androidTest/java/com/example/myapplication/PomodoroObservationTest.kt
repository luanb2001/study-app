package com.example.myapplication

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.PictureInPictureParams
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.data.service.PomodoroNotificationService
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PomodoroObservationTest : OfflineStudyUiTest() {
    private val owner = DeviceIdentityStore(this.context).installationId()
    private val otherOwner = java.util.UUID.randomUUID().toString()
    private val appPreferences = this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val previousOnboarding = this.appPreferences.all["has_completed_onboarding"] as Boolean?
    private var prepared = false
    private val paused = PomodoroSessionState(
        subject = "Química", studyMinutes = 10, breakMinutes = 2, sessionCount = 3,
        currentSession = 2, phase = PomodoroPhase.STUDY, remainingSeconds = 521, isRunning = false,
        deadlineElapsedRealtime = 0L, completedStudyMinutes = 10, completedSessionCount = 1,
        isReview = false, scheduledStudyId = "", studyEntryId = "timer-observation"
    )

    @Before
    fun prepare() {
        this.assertOfflineAndSignedOut()
        assumeTrue("Use uma instalação sem cronômetro ativo.", PomodoroSessionStore.load(this.context, this.owner) == null)
        this.prepared = true
        this.appPreferences.edit().putBoolean("has_completed_onboarding", true).commit()
        PomodoroSessionStore.save(this.context, this.paused, this.owner)
    }

    @After
    fun cleanUp() {
        if (!this.prepared) return

        PomodoroNotificationService.stop(this.context)
        PomodoroSessionStore.clear(this.context, this.owner)
        PomodoroSessionStore.clear(this.context, this.otherOwner)
        val editor = this.appPreferences.edit()
        this.previousOnboarding?.let { editor.putBoolean("has_completed_onboarding", it) }
            ?: editor.remove("has_completed_onboarding")
        editor.commit()
    }

    @Test
    fun retryRestoresTheScopedSessionBeforeEnablingStudyNavigation() {
        this.context.getSharedPreferences("pomodoro_session", Context.MODE_PRIVATE)
            .edit().putString("${this.owner}.study_minutes", "invalid").commit()
        ActivityScenario.launch(MainActivity::class.java).use {
            this.awaitVisible(this.context.getString(R.string.pomodoro_load_error))
            PomodoroSessionStore.save(this.context, this.paused, this.owner)
            this.click(this.context.getString(R.string.try_again))
            this.awaitVisible(this.paused.subject)
            this.click(this.context.getString(R.string.active_session_title))
            this.awaitVisible(this.context.getString(R.string.resume_study))
            this.awaitVisible("08:41")
        }
    }

    @Test
    fun homeTimerAndPictureInPictureFollowTheOwnersSessionAndDeadline() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val info = automation.serviceInfo
        val originalFlags = info.flags
        info.flags = originalFlags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        automation.serviceInfo = info
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                this.awaitVisible("08:41")
                this.click(this.context.getString(R.string.active_session_title))
                this.awaitVisible("08:41")
                this.click(this.context.getString(R.string.resume_study))
                this.awaitVisible(this.context.getString(R.string.pause))
                this.click(this.context.getString(R.string.nav_subjects))
                this.awaitVisible(this.context.getString(R.string.subject_search_hint))
                scenario.onActivity { activity ->
                    assertTrue(activity.enterPictureInPictureMode(PictureInPictureParams.Builder().build()))
                }

                val first = this.awaitPipClock { it in 1..521 }
                this.awaitPipClock { it in 1 until first }
                PomodoroNotificationService.pause(this.context)
                val pausedBreak = this.paused.copy(phase = PomodoroPhase.BREAK, remainingSeconds = 87)
                // Wait until the service has persisted its pause before simulating a phase update.
                val deadline = SystemClock.elapsedRealtime() + 5_000L

                while (PomodoroSessionStore.load(this.context, this.owner)?.isRunning == true) {
                    assertTrue("O serviço não pausou a sessão.", SystemClock.elapsedRealtime() < deadline)
                    SystemClock.sleep(50L)
                }

                PomodoroSessionStore.save(this.context, pausedBreak, this.owner)
                this.awaitPipClock { it == 87 }
                PomodoroSessionStore.save(this.context, this.paused, this.otherOwner)
                PomodoroSessionStore.clear(this.context, this.owner)
                this.awaitPipClock { it == 0 }
            }
        } finally {
            info.flags = originalFlags
            automation.serviceInfo = info
        }
    }

    private fun awaitPipClock(matches: (Int) -> Boolean): Int {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val deadline = SystemClock.elapsedRealtime() + 10_000L

        do {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) automation.clearCache()

            val root = automation.windows.firstOrNull { it.isInPictureInPictureMode }?.root
            val seconds = root?.let { this.clockSeconds(it) }

            if (seconds != null && matches(seconds)) return seconds

            SystemClock.sleep(100L)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("O relógio da janela flutuante não apresentou o tempo esperado.")
    }

    private fun clockSeconds(node: AccessibilityNodeInfo): Int? {
        val clock = node.text?.toString()?.split(':')

        if (clock?.size == 2) {
            val minutes = clock[0].toIntOrNull()
            val seconds = clock[1].toIntOrNull()

            if (minutes != null && seconds != null) return minutes * 60 + seconds

        }

        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { this.clockSeconds(it) }?.let { return it }
        }

        return null
    }
}
