package com.example.myapplication

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.study.data.local.StudyDatabase
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemoteFlashcardGenerationUiTest : OfflineStudyUiTest() {
    @Test
    fun retriesAfterConnectionLossAndQuotaThenSavesOnlySelectedCardsFromBothInputs() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("t21Https") == "true")
        check(BuildConfig.API_BASE_URL == "https://localhost:18443")
        val session = StudyApiClient().authenticate("t21@example.test", "T21-synthetic-password")
        AccountSessionStore(this.context).save(session)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            this.click(this.context.getString(R.string.onboarding_skip))
            this.openCollection()
            this.openGeneration("Órbitas")
            this.click(this.context.getString(R.string.flashcards_generate_submit), scroll = true)
            this.awaitVisible(this.context.getString(R.string.flashcards_generation_connection))
            this.click(this.context.getString(R.string.flashcards_retry))
            this.awaitVisible(this.context.getString(R.string.flashcards_generation_quota))
            this.assertDisabled(this.context.getString(R.string.flashcards_retry))
            scenario.recreate()
            this.awaitVisible(this.context.getString(R.string.flashcards_generation_quota))
            this.click(this.context.getString(R.string.flashcards_retry))
            this.awaitVisible("Pergunta por assunto")
            this.click(this.context.getString(R.string.flashcard_include_accessibility, "Descartar por assunto"), scroll = true)
            this.scrollToTop()
            this.click(this.context.getString(R.string.flashcard_edit_accessibility, "Pergunta por assunto"), scroll = true)
            this.setText(this.context.getString(R.string.flashcard_answer_label), "Resposta editada")
            this.click(this.context.getString(R.string.flashcard_save))
            this.click(this.context.getString(R.string.flashcards_save_selected, 1))
            this.awaitVisible("Resposta editada")

            this.openGeneration("Catálogo fictício")
            this.setText(this.context.getString(R.string.flashcards_source_text), "Lumera tem sete luas.")
            this.click(this.context.getString(R.string.flashcards_generate_submit), scroll = true)
            this.awaitVisible("Pergunta por texto")
            this.click(this.context.getString(R.string.flashcard_include_accessibility, "Descartar por texto"), scroll = true)
            this.click(this.context.getString(R.string.flashcards_save_selected, 1))
            this.awaitVisible(this.context.getString(R.string.flashcards_generate_from_any_text), scroll = true)
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            this.openCollection()
            this.click("Órbitas", scroll = true)
            this.awaitVisible("Pergunta por assunto", scroll = true)
            this.click(this.context.getString(R.string.back))
            this.click("Catálogo fictício", scroll = true)
            this.awaitVisible("Pergunta por texto", scroll = true)
            StudyDatabase(this.context).use { database ->
                val stored = database.loadFlashcards(session.accountId)
                assertEquals(
                    mapOf(
                        "Pergunta por assunto" to ("Órbitas" to "Resposta editada"),
                        "Pergunta por texto" to ("Catálogo fictício" to "Sete luas")
                    ),
                    stored.associate { it.question to (it.subject to it.answer) }
                )
                assertEquals(2, stored.size)
            }
        }
    }

    private fun openCollection() {
        this.click(this.context.getString(R.string.nav_subjects))
        this.click(this.context.getString(R.string.flashcards_title))
    }

    private fun openGeneration(subject: String) {
        this.click(this.context.getString(R.string.flashcards_generate_from_any_text), scroll = true)
        this.setText(this.context.getString(R.string.sync_field_subject), subject)
    }
}
