package com.example.myapplication

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.core.data.THEME_MODE_PREFERENCE_KEY
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Capturas das telas principais nos temas claro e escuro, para comparar com o
 * documento de design. Não verifica nada além de a tela abrir: as imagens ficam em
 * files/design-shots no armazenamento externo do app, para conferência manual.
 */
@RunWith(AndroidJUnit4::class)
class DesignScreenshotsTest : OfflineStudyUiTest() {
    private val today = LocalDate.now()
    private val output by lazy { File(this.context.getExternalFilesDir(null), "design-shots").apply { mkdirs() } }

    @Before
    fun setUp() {
        this.assertOfflineAndSignedOut()
        val owner = DeviceIdentityStore(this.context).installationId()
        assertTrue(this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit())
        StudyDatabase(this.context).use { database ->
            database.replaceStudies(owner, listOf(
                StudyEntry(this.today.minusDays(40), "Geografia", "Relevo.", 50, id = "geografia"),
                StudyEntry(this.today.minusDays(12), "Revolução Francesa", "Causas.", 75, 3, id = "revolucao"),
                StudyEntry(this.today.minusDays(3), "Redes", "Camadas.", 100, 4, id = "redes"),
                StudyEntry(this.today.minusDays(1), "Funções do 2º grau", "Vértice.", 50, 2, id = "funcoes"),
                StudyEntry(this.today, "Inglês", "Phrasal verbs.", 25, id = "ingles-hoje")
            ))
            database.replaceReviews(owner, listOf(
                ReviewSchedule("Redes", this.today.minusDays(2), 1, id = "redes"),
                ReviewSchedule("Funções do 2º grau", this.today, 0, id = "funcoes"),
                ReviewSchedule("Revolução Francesa", this.today, 2, id = "revolucao"),
                ReviewSchedule("Geografia", this.today.plusDays(5), 3, id = "geografia")
            ))
            database.replaceScheduledStudies(owner, listOf(
                ScheduledStudy(this.today, "Inglês", 2, 25, 5, id = "ingles"),
                ScheduledStudy(this.today.plusDays(2), "Química", 3, 25, 5, id = "quimica")
            ))
        }
    }

    @Test
    fun captureMainScreensInBothThemes() {

        for (mode in listOf(AppThemeMode.LIGHT, AppThemeMode.DARK)) {
            this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().putString(THEME_MODE_PREFERENCE_KEY, mode.preferenceValue).commit()
            val theme = mode.preferenceValue

            ActivityScenario.launch(MainActivity::class.java).use {
                this.awaitVisible(this.context.getString(R.string.nav_home))
                this.capture("$theme-01-inicio")
                this.scrollForward()
                this.capture("$theme-02-inicio-fim")
                this.click(this.context.getString(R.string.nav_calendar))
                this.capture("$theme-03-calendario")
                this.click(this.context.getString(R.string.nav_subjects))
                this.capture("$theme-04-assuntos")
                this.click(this.context.getString(R.string.nav_profile))
                this.capture("$theme-05-perfil")
                this.scrollForward()
                this.capture("$theme-06-perfil-fim")
            }

        }

    }

    @Test
    fun captureSecondaryScreensInLightTheme() {
        this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putString(THEME_MODE_PREFERENCE_KEY, AppThemeMode.LIGHT.preferenceValue).commit()

        ActivityScenario.launch(MainActivity::class.java).use {
            this.click(this.context.getString(R.string.home_review_subject, "Redes"))
            this.capture("light-07-revisao")
            this.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            this.click(this.context.getString(R.string.nav_subjects))
            this.click(this.context.getString(R.string.shelf_search))
            this.setText(this.context.getString(R.string.subject_search_hint), "Redes")
            this.click("Redes")
            this.awaitVisible(this.context.getString(R.string.subject_history_title))
            this.capture("light-08-assunto")
            this.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            this.click(this.context.getString(R.string.nav_profile))
            this.click(this.context.getString(R.string.profile_settings))
            this.capture("light-09-configuracoes")
        }

    }

    private fun scrollForward() {
        this.uiAutomation.executeShellCommand("input swipe 540 1800 540 600 300").close()
        SystemClock.sleep(SETTLE_MILLIS)
    }

    private fun capture(name: String) {
        SystemClock.sleep(SETTLE_MILLIS)
        val bitmap = this.uiAutomation.takeScreenshot() ?: return
        File(this.output, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val SETTLE_MILLIS = 900L
    }
}
