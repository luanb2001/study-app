package com.example.myapplication

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GeneratedFlashcardCollectionUiTest : OfflineStudyUiTest() {
    @Test
    fun cancellingAnEditedBatchPreservesTheCollectionAndItsQueueAfterReopening() {
        this.assertOfflineAndSignedOut()
        val owner = DeviceIdentityStore(this.context).installationId()
        val original = StoredFlashcard("Kotlin", "Pergunta já salva", "Resposta já salva")
        val study = StudyEntry(LocalDate.now(), "Biologia", "As células são a unidade da vida.", 25)
        val originalQueue = StudyDatabase(this.context).use { database ->
            // Examples are offered only for subjects with a recorded study.
            database.replaceStudies(owner, listOf(study))
            database.saveFlashcard(owner, original, creating = true)
            database.pendingChanges(owner, 10).map { it.changeId }
        }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            this.click(this.context.getString(R.string.onboarding_skip))
            this.openCollection()
            this.click(study.subject)
            this.click(this.context.getString(R.string.flashcards_generate))
            this.click(this.context.getString(R.string.flashcards_generate_examples))
            this.awaitVisible(this.context.getString(R.string.flashcards_save_selected, 3))
            this.click(this.context.getString(R.string.flashcard_edit), scroll = true)
            this.setText(this.context.getString(R.string.flashcard_answer_label), "Rascunho que será cancelado")
            this.click(this.context.getString(R.string.flashcard_save))
            this.awaitVisible("Rascunho que será cancelado")
            scenario.recreate()
            this.awaitVisible("Rascunho que será cancelado")
            this.click(this.context.getString(R.string.cancel))
            this.awaitVisible(this.context.getString(R.string.flashcards_subject_empty))
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            this.openCollection()
            this.click(original.subject)
            this.click(original.question)
            this.awaitVisible(original.answer)
            StudyDatabase(this.context).use { database ->
                assertEquals(listOf(original), database.loadFlashcards(owner))
                assertEquals(originalQueue, database.pendingChanges(owner, 10).map { it.changeId })
            }
        }
    }

    private fun openCollection() {
        this.click(this.context.getString(R.string.nav_subjects))
        this.click(this.context.getString(R.string.flashcards_title))
    }
}
