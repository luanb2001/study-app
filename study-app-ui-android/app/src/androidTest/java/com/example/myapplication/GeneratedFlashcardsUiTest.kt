package com.example.myapplication

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.ui.FlashcardsScreen
import com.example.myapplication.feature.study.ui.GeneratedFlashcardsScreen
import com.example.myapplication.ui.theme.StudyTheme
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GeneratedFlashcardsUiTest : OfflineStudyUiTest() {
    @Test
    fun savesOnlyChosenCardsAtomicallyAndRetriesAfterFailure() {
        this.assertOfflineAndSignedOut()
        val owner = UUID.randomUUID().toString()
        val databaseName = "t19-$owner.db"
        val original = StoredFlashcard("Física", "Cartão anterior", "Resposta anterior")
        val cards = listOf(
            Flashcard("Editar este cartão", "Resposta inicial"),
            Flashcard("Desmarcar este cartão", "Resposta 2"),
            Flashcard("Remover este cartão", "Resposta 3"),
            Flashcard("Manter este cartão", "Resposta 4")
        )
        val generator = ControlledGenerator()
        val closed = mutableStateOf(false)

        try {
            StudyDatabase(this.context, databaseName).use { database ->
                database.saveFlashcard(owner, original, creating = true)
                val studyRepository = LocalStudyRepository(
                    this.context,
                    LocalStudyDataStore(this.context, owner, database),
                    ReviewScheduleStore(this.context, owner, database),
                    authenticatedAccountId = null,
                    accountId = owner
                )
                ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        activity.setContent {
                            StudyTheme {
                                if (closed.value) {
                                    Text("Lote salvo")
                                } else {
                                    GeneratedFlashcardsScreen(
                                        FlashcardGenerationRequest(original.subject, emptyList()), generator,
                                        studyRepository::saveGeneratedFlashcards, onClose = { closed.value = true }
                                    )
                                }
                            }
                        }
                    }

                    this.awaitVisible(this.context.getString(R.string.flashcards_generating))
                    generator.respond(Result.success(emptyList()))
                    this.awaitVisible(this.context.getString(R.string.flashcards_generation_empty))
                    this.click(this.context.getString(R.string.flashcards_retry))
                    generator.respond(Result.failure(IOException("falha sintética")))
                    this.awaitVisible(this.context.getString(R.string.flashcards_generation_error))
                    this.click(this.context.getString(R.string.flashcards_retry))
                    generator.respond(Result.success(cards))

                    this.click(this.context.getString(R.string.flashcard_edit_accessibility, cards[0].question))
                    this.setText(this.context.getString(R.string.flashcard_question_label), "Pergunta editada")
                    this.setText(this.context.getString(R.string.flashcard_answer_label), "Resposta editada")
                    this.click(this.context.getString(R.string.flashcard_save))
                    this.awaitVisible("Pergunta editada")
                    this.click(this.context.getString(R.string.flashcard_include_accessibility, cards[1].question), scroll = true)
                    this.click(this.context.getString(R.string.flashcard_remove_accessibility, cards[2].question), scroll = true)

                    assertEquals(listOf(original), database.loadFlashcards(owner))
                    val originalQueue = database.pendingChanges(owner, 10).map { it.changeId }

                    database.writableDatabase.execSQL(
                        """
                        CREATE TRIGGER t19_fail_second_card BEFORE INSERT ON pending_changes
                        WHEN NEW.entity_type = 'FLASHCARD' AND instr(NEW.payload, 'Manter este cartão') > 0
                        BEGIN SELECT RAISE(ABORT, 'falha sintética depois do primeiro cartão'); END
                        """.trimIndent()
                    )
                    this.click(this.context.getString(R.string.flashcards_save_selected, 2))
                    this.awaitVisible(this.context.getString(R.string.study_change_save_error))
                    assertEquals(listOf(original), database.loadFlashcards(owner))
                    assertEquals(originalQueue, database.pendingChanges(owner, 10).map { it.changeId })

                    database.writableDatabase.execSQL("DROP TRIGGER t19_fail_second_card")
                    this.click(this.context.getString(R.string.flashcards_save_selected, 2))
                    this.awaitVisible("Lote salvo")
                }
            }

            StudyDatabase(this.context, databaseName).use { reopened ->
                val persisted = reopened.loadFlashcards(owner).associateBy { it.question }
                assertEquals(setOf(original.question, "Pergunta editada", cards[3].question), persisted.keys)
                assertEquals(original, persisted.getValue(original.question))
                assertEquals("Resposta editada", persisted.getValue("Pergunta editada").answer)
                val queue = reopened.pendingChanges(owner, 10)
                assertEquals(3, queue.size)
                assertEquals(persisted.values.map { it.id }.toSet(), queue.map { it.entityId }.toSet())
                assertTrue(queue.all { it.entityType == StudyDatabase.FLASHCARD && it.baseVersion == 0L })
                assertEquals(persisted.keys, queue.map { it.payload?.getString("question") }.toSet())
                val alreadySaved = persisted.values.filterNot { it.id == original.id }
                assertFalse(reopened.saveGeneratedFlashcards(owner, alreadySaved))
                assertEquals(queue.map { it.changeId }, reopened.pendingChanges(owner, 10).map { it.changeId })
            }
        } finally {
            this.context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun canStillRevealAndRateCardsAfterGenerationRetries() {
        val generator = ControlledGenerator()
        val cards = listOf(Flashcard("Pergunta A", "Resposta A"), Flashcard("Pergunta B", "Resposta B"))
        val ratings = mutableListOf<ReviewDifficulty>()
        val due = LocalDate.of(2026, 12, 3)
        val finished = mutableStateOf(false)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    StudyTheme {
                        if (finished.value) {
                            Text("Avaliação concluída")
                        } else {
                            FlashcardsScreen(
                                subject = "Física", studies = emptyList(), flashcardGenerator = generator,
                                onBack = {}, onComplete = { difficulty ->
                                    ratings.add(difficulty)
                                    ReviewSchedule("Física", due, intervalIndex = 0)
                                },
                                onFinish = { finished.value = true }
                            )
                        }
                    }
                }
            }

            this.awaitVisible(this.context.getString(R.string.flashcards_generating))
            generator.respond(Result.failure(IOException("falha sintética")))
            this.awaitVisible(this.context.getString(R.string.flashcards_generation_error))
            this.click(this.context.getString(R.string.flashcards_retry))
            generator.respond(Result.success(emptyList()))
            this.awaitVisible(this.context.getString(R.string.flashcards_generation_empty))
            this.click(this.context.getString(R.string.flashcards_retry))
            generator.respond(Result.success(cards))
            this.awaitVisible(cards[0].question)
            this.assertNotVisible(cards[0].answer)
            this.click(this.context.getString(R.string.reveal_flashcard_answer))
            this.awaitVisible(cards[0].answer)
            this.click(this.context.getString(R.string.flashcard_hard))
            this.awaitVisible(cards[1].question)
            this.assertNotVisible(cards[1].answer)
            this.click(this.context.getString(R.string.reveal_flashcard_answer))
            this.click(this.context.getString(R.string.flashcard_easy))
            this.awaitVisible(this.context.getString(R.string.flashcards_completed_title))
            val nextReview = this.format(LocalDate.of(2026, 12, 3), R.string.date_format_numeric)
            this.awaitVisible(this.context.getString(R.string.flashcards_next_review, nextReview))
            this.click(this.context.getString(R.string.flashcards_finish))
            this.awaitVisible("Avaliação concluída")
            scenario.onActivity { assertEquals(listOf(ReviewDifficulty.HARD), ratings) }
        }
    }

    @Test
    fun cannotSaveAnEmptySelection() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            val generator = ControlledGenerator()
            generator.respond(Result.success(listOf(Flashcard("Pergunta única", "Resposta única"))))
            scenario.onActivity { activity ->
                activity.setContent {
                    StudyTheme {
                        GeneratedFlashcardsScreen(
                            FlashcardGenerationRequest("Física", emptyList()), generator,
                            onSave = { error("Nenhum cartão deveria ser salvo") },
                            onClose = {}
                        )
                    }
                }
            }

            this.click(this.context.getString(R.string.flashcard_include_accessibility, "Pergunta única"))
            val save = this.context.getString(R.string.flashcards_save_selected, 0)
            this.assertDisabled(save)
            this.click(this.context.getString(R.string.flashcard_remove_accessibility, "Pergunta única"))
            this.awaitVisible(this.context.getString(R.string.flashcards_drafts_empty))
            this.assertDisabled(save)
        }
    }

    private class ControlledGenerator : FlashcardGenerator {
        private val results = Channel<Result<List<Flashcard>>>(Channel.UNLIMITED)

        fun respond(result: Result<List<Flashcard>>) {
            check(this.results.trySend(result).isSuccess)
        }

        override suspend fun generate(request: FlashcardGenerationRequest) = this.results.receive()
    }
}
