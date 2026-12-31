package com.example.myapplication

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppLanguageStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLanguageUiTest : OfflineStudyUiTest() {

    @Before
    fun setUp() {
        this.assertOfflineAndSignedOut()
        AppLanguageStore.select(this.context, AppLanguage.SYSTEM)
        assertTrue(this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit())
    }

    @After
    fun tearDown() {
        AppLanguageStore.select(this.context, AppLanguage.SYSTEM)
    }

    @Test
    fun theChosenLanguageIsAppliedAndKeptWhenTheAppOpensAgain() {
        val system = this.context.getString(R.string.profile_theme_system)
        val profile = this.context.getString(R.string.nav_profile)
        val settings = this.context.getString(R.string.profile_settings)
        val language = this.context.getString(R.string.profile_language)

        ActivityScenario.launch(MainActivity::class.java).use {
            this.click(profile)
            this.click(settings)
            this.click(language)
            this.awaitVisible(system)

            // The dialog stays open, already in the new language.
            this.click("Español")
            this.awaitVisible("Elige el idioma de la aplicación.")
            this.click("English")
            this.awaitVisible("Choose the app language.")
            this.click("Português (Brasil)")
            this.awaitVisible("Escolha o idioma do aplicativo.")
            this.click("Concluído")
            this.awaitVisible("Configurações")
        }

        assertEquals(AppLanguage.PORTUGUESE, AppLanguageStore.current(this.context))

        ActivityScenario.launch(MainActivity::class.java).use {
            this.click("Perfil")
            this.click("Configurações")
            this.awaitVisible("Português (Brasil)")
        }
    }

    @Test
    fun theContextOfOlderAndroidVersionsChangesOnlyTheLanguage() {
        val localized = AppLanguageStore.localizedContext(this.context, AppLanguage.SPANISH)

        assertEquals("es", localized.getString(R.string.app_language_tag))
        assertEquals(this.appearance(this.context), this.appearance(localized))
    }

    private fun appearance(context: Context): List<Any> = with(context.resources.configuration) {
        listOf(this.orientation, this.screenWidthDp, this.screenHeightDp, this.uiMode, this.fontScale, this.densityDpi)
    }
}
