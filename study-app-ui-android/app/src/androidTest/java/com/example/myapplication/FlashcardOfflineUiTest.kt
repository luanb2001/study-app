package com.example.myapplication

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardOfflineUiTest : OfflineStudyUiTest() {
    @Test
    fun createsAndEditsACardAndReadsItAfterReopeningWithoutNetwork() {
        this.assertOfflineAndSignedOut()
        val installation = DeviceIdentityStore(this.context).installationId()

        ActivityScenario.launch(MainActivity::class.java).use {
            this.click(this.context.getString(R.string.onboarding_skip))
            this.openFlashcards()
            this.click(this.context.getString(R.string.flashcard_new))
            this.setText(this.context.getString(R.string.sync_field_subject), "Química")
            this.setText(this.context.getString(R.string.flashcard_question_label), "Símbolo do ouro?")
            this.setText(this.context.getString(R.string.flashcard_answer_label), "A")
            this.click(this.context.getString(R.string.flashcard_save))
            // The list now shows the subject; its cards are on the subject's screen.
            this.click("Química")
            this.click("Símbolo do ouro?")
            this.click(this.context.getString(R.string.flashcard_edit))
            this.setText(this.context.getString(R.string.flashcard_answer_label), "Au")
            this.click(this.context.getString(R.string.flashcard_save))
            this.awaitVisible("Au")
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            this.openFlashcards()
            this.click("Química")
            this.click("Símbolo do ouro?")
            this.awaitVisible("Au")
            StudyDatabase(this.context).use { db ->
                val card = db.loadFlashcards(installation).single()
                assertEquals("Au", card.answer)
                val queue = db.pendingChanges(installation, 10)
                assertEquals(listOf(card.id, card.id), queue.map { it.entityId })
                assertEquals(listOf(0L, 1L), queue.map { it.baseVersion })
            }
        }
    }

    private fun openFlashcards() {
        this.click(this.context.getString(R.string.nav_subjects))
        this.click(this.context.getString(R.string.flashcards_title))
    }
}
