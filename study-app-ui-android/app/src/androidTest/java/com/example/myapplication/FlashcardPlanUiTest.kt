package com.example.myapplication

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.FlashcardGenerationQuota
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardMaterialSize
import com.example.myapplication.feature.study.domain.FlashcardPart
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.ui.StudyMetadataFlashcardGenerationScreen
import com.example.myapplication.ui.theme.StudyTheme
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardPlanUiTest : OfflineStudyUiTest() {
    private val generator = FakeGenerator()
    private val saved = CopyOnWriteArrayList<StoredFlashcard>()

    @Test
    fun eachChoiceShowsItsCostAndTenIsOneOrdinaryGeneration() {
        this.launch {
            this.awaitVisible(this.text(R.string.flashcards_plan_title), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_plan_up_to, 30), scroll = true)
            this.awaitVisible(this.plural(R.plurals.flashcards_plan_cost, 2), scroll = true)
            this.awaitVisible(this.plural(R.plurals.flashcards_plan_cost_up_to, 3), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_plan_quota, 2, 10), scroll = true)
            // Ten fits in the day's two generations left, so there is no warning.
            this.assertNotVisible(this.text(R.string.flashcards_plan_quota_short))

            this.click(this.text(R.string.flashcards_study_generation_confirm), scroll = true)
            this.awaitVisible("Pergunta 1?", scroll = true)
            assertEquals(listOf(10), this.generator.single.map { it.cardCount })
            assertTrue(this.generator.parts.isEmpty())
        }
    }

    @Test
    fun allTheContentWarnsAboutTheQuotaAndKeepsThePartsMadeWhenItRunsOut() {
        this.generator.failAt = 3
        this.launch {
            this.click(this.text(R.string.flashcards_plan_all), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_plan_quota_short), scroll = true)

            this.click(this.text(R.string.flashcards_study_generation_confirm), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_generation_parts_missing_title, 2, 3), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_generation_quota), scroll = true)
            assertEquals(listOf(1, 2, 3), this.generator.parts.map { it.second })
            assertTrue(this.generator.parts.all { it.third })

            this.click(this.text(R.string.flashcards_save_selected, 4), scroll = true)
            this.waitUntil { this.saved.size == 4 }
            assertEquals(listOf("Parte 1, pergunta 1?", "Parte 1, pergunta 2?", "Parte 2, pergunta 1?",
                "Parte 2, pergunta 2?"), this.saved.map { it.question })
        }
    }

    @Test
    fun littleContentTurnsOffTheLargerChoicesAndShowsWhatAllTheContentMakes() {
        this.generator.size = FlashcardMaterialSize(estimatedCards = 6, partCount = 1)
        this.launch {
            this.awaitVisible(this.text(R.string.flashcards_plan_too_little, 20), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_plan_too_little, 30), scroll = true)
            this.awaitVisible(this.context.resources.getQuantityString(
                R.plurals.flashcards_plan_help_all_estimate, 6, 6), scroll = true)
            this.assertDisabled(this.text(R.string.flashcards_plan_up_to, 30))
            // One part fits in the two generations left, so there is no warning for all the content.
            this.click(this.text(R.string.flashcards_plan_all), scroll = true)
            this.assertNotVisible(this.text(R.string.flashcards_plan_quota_short))
        }
    }

    private fun launch(test: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    StudyTheme {
                        StudyMetadataFlashcardGenerationScreen(
                            subject = "Biologia",
                            studies = listOf(StudyEntry(LocalDate.of(2026, 12, 16), "Biologia", "Células.", 25, 1)),
                            flashcardGenerator = this.generator,
                            notionPageSourceProvider = null,
                            onSave = { cards ->
                                this.saved += cards
                                true
                            },
                            onNotionSourceChosen = { _, _ -> true },
                            onClose = {}
                        )
                    }
                }
            }
            test()
        }
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = android.os.SystemClock.elapsedRealtime() + 5_000L

        while (!condition() && android.os.SystemClock.elapsedRealtime() < deadline) {
            android.os.SystemClock.sleep(50L)
        }

        assertTrue(condition())
    }

    private fun text(resource: Int, vararg arguments: Any): String = this.context.getString(resource, *arguments)

    private fun plural(resource: Int, count: Int): String =
        this.context.resources.getQuantityString(resource, count, count)

    private class FakeGenerator : FlashcardGenerator {
        val single = CopyOnWriteArrayList<FlashcardGenerationRequest>()
        val parts = CopyOnWriteArrayList<Triple<FlashcardGenerationRequest, Int, Boolean>>()
        @Volatile var failAt = 0
        @Volatile var size: FlashcardMaterialSize? = null

        override suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>> {
            this.single += request
            return Result.success(listOf(Flashcard("Pergunta 1?", "Resposta.")))
        }

        override suspend fun generatePart(
            request: FlashcardGenerationRequest, part: Int, split: Boolean
        ): Result<FlashcardPart> {
            this.parts += Triple(request, part, split)

            if (part == this.failAt) {
                return Result.failure(FlashcardGenerationFailure(FlashcardGenerationError.QUOTA))
            }

            val cards = (1..2).map { Flashcard("Parte $part, pergunta $it?", "Resposta $it.") }
            return Result.success(FlashcardPart(cards, part, 3))
        }

        override suspend fun flashcardMaterialSize(request: FlashcardGenerationRequest): Result<FlashcardMaterialSize> =
            this.size?.let { Result.success(it) } ?: Result.failure(IllegalStateException("Sem estimativa."))

        override suspend fun generationQuota(): Result<FlashcardGenerationQuota> =
            Result.success(FlashcardGenerationQuota(remaining = 2, dailyLimit = 10))
    }
}
