package com.example.myapplication

import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.FlashcardGenerationPlan
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardMaterialSize
import com.example.myapplication.feature.study.domain.FlashcardPart
import com.example.myapplication.feature.study.domain.FlashcardPlannedGeneration
import com.example.myapplication.feature.study.domain.MAX_PREVIOUS_QUESTIONS
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardPlannedGenerationTest {
    private val request = FlashcardGenerationRequest("Biologia", emptyList(), previousQuestions = listOf("Antiga?"))

    @Test
    fun upToTwentyIsOneOrdinaryGenerationWithItsCount() = runBlocking {
        val generator = FakeGenerator()

        val result = FlashcardPlannedGeneration.generate(
            generator, this@FlashcardPlannedGenerationTest.request.copy(plan = FlashcardGenerationPlan.UP_TO_20)
        ).getOrThrow()

        assertEquals(listOf(20), generator.single.map { it.cardCount })
        assertTrue(generator.parts.isEmpty())
        assertTrue(result.complete)
        assertEquals(20, result.cards.size)
    }

    @Test
    fun thirtyAsksTwentyThenTenMoreOnTheSameMaterialWithoutRepeating() = runBlocking {
        val generator = FakeGenerator()
        val progress = mutableListOf<Pair<Int, Int>>()

        val result = FlashcardPlannedGeneration.generate(
            generator, this@FlashcardPlannedGenerationTest.request.copy(plan = FlashcardGenerationPlan.UP_TO_30)
        ) { part, partCount -> progress += part to partCount }.getOrThrow()

        assertEquals(listOf(1 to 2, 2 to 2), progress)
        assertEquals(listOf(Triple(1, false, 20), Triple(2, false, 10)), generator.parts.map { (r, p, s) -> Triple(p, s, r.cardCount) })
        // The second call knows what the first one made, newest first, then the questions saved before.
        val second = generator.parts[1].first
        assertEquals("P1-20?", second.previousQuestions.first())
        assertEquals("Antiga?", second.previousQuestions.last())
        assertTrue(second.plan == null)
        assertEquals(30, result.cards.size)
        assertTrue(result.complete)
    }

    @Test
    fun allTheContentFollowsThePartCountTheServerFoundAndDropsRepeatedQuestions() = runBlocking {
        val generator = FakeGenerator(partCount = 3, repeatFirst = true)

        val result = FlashcardPlannedGeneration.generate(
            generator, this@FlashcardPlannedGenerationTest.request.copy(plan = FlashcardGenerationPlan.ALL_CONTENT)
        ).getOrThrow()

        assertEquals(listOf(1, 2, 3), generator.parts.map { it.second })
        assertTrue(generator.parts.all { it.third })
        assertEquals(3, result.partCount)
        // Parts 2 and 3 each repeated the first question, which is kept once.
        assertEquals(58, result.cards.size)
        assertEquals(result.cards.size, result.cards.map { it.question.lowercase() }.distinct().size)
        assertTrue(generator.parts.all { it.first.previousQuestions.size <= MAX_PREVIOUS_QUESTIONS })
    }

    @Test
    fun aLaterFailureKeepsThePartsMadeAndAFirstFailureFailsTheGeneration() = runBlocking {
        val quota = FlashcardGenerationFailure(FlashcardGenerationError.QUOTA, 1_000L)
        val laterFails = FakeGenerator(partCount = 3, failAt = 3, failure = quota)

        val partial = FlashcardPlannedGeneration.generate(
            laterFails, this@FlashcardPlannedGenerationTest.request.copy(plan = FlashcardGenerationPlan.ALL_CONTENT)
        ).getOrThrow()

        assertFalse(partial.complete)
        assertEquals(2, partial.partsDone)
        assertEquals(40, partial.cards.size)
        assertSame(quota, partial.failure)

        val firstFails = FakeGenerator(partCount = 3, failAt = 1, failure = quota)
        val failed = FlashcardPlannedGeneration.generate(
            firstFails, this@FlashcardPlannedGenerationTest.request.copy(plan = FlashcardGenerationPlan.ALL_CONTENT)
        )

        assertSame(quota, failed.exceptionOrNull())
        assertEquals(1, firstFails.parts.size)
    }

    @Test
    fun withoutAPlanTheRequestIsGeneratedAsBefore() = runBlocking {
        val generator = FakeGenerator()

        val result = FlashcardPlannedGeneration.generate(generator, this@FlashcardPlannedGenerationTest.request.copy(cardCount = 7))
            .getOrThrow()

        assertEquals(listOf(7), generator.single.map { it.cardCount })
        assertNull(result.failure)
    }

    @Test
    fun choicesFollowHowMuchTheMaterialHolds() {
        val halfPage = FlashcardMaterialSize(estimatedCards = 6, partCount = 1)
        val mediumPage = FlashcardMaterialSize(estimatedCards = 20, partCount = 2)
        val longPage = FlashcardMaterialSize(estimatedCards = 45, partCount = 3)

        assertEquals(listOf(FlashcardGenerationPlan.UP_TO_10, FlashcardGenerationPlan.ALL_CONTENT), this.fitting(halfPage))
        assertEquals(listOf(FlashcardGenerationPlan.UP_TO_10, FlashcardGenerationPlan.UP_TO_20,
            FlashcardGenerationPlan.ALL_CONTENT), this.fitting(mediumPage))
        assertEquals(FlashcardGenerationPlan.entries, this.fitting(longPage))
        // Offline nothing is known, so every choice stays.
        assertEquals(FlashcardGenerationPlan.entries, this.fitting(null))
        // "All the content" uses one generation per part, once the parts are known.
        assertEquals(1, FlashcardGenerationPlan.ALL_CONTENT.calls(halfPage))
        assertEquals(3, FlashcardGenerationPlan.ALL_CONTENT.calls(null))
        assertEquals(2, FlashcardGenerationPlan.UP_TO_30.calls(halfPage))
    }

    private fun fitting(size: FlashcardMaterialSize?) = FlashcardGenerationPlan.entries.filter { it.fits(size) }

    private class FakeGenerator(
        private val partCount: Int = 1,
        private val repeatFirst: Boolean = false,
        private val failAt: Int = 0,
        private val failure: Throwable? = null
    ) : FlashcardGenerator {
        val single = mutableListOf<FlashcardGenerationRequest>()
        val parts = mutableListOf<Triple<FlashcardGenerationRequest, Int, Boolean>>()

        override suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>> {
            this.single += request
            return Result.success(this.cards("U", request.cardCount))
        }

        override suspend fun generatePart(
            request: FlashcardGenerationRequest, part: Int, split: Boolean
        ): Result<FlashcardPart> {
            this.parts += Triple(request, part, split)

            if (part == this.failAt) return Result.failure(checkNotNull(this.failure))

            val cards = this.cards("P$part", request.cardCount).let {
                if (this.repeatFirst && part > 1) listOf(Flashcard("p1-1? ", "R")) + it.drop(1) else it
            }
            return Result.success(FlashcardPart(cards, part, if (split) this.partCount else 1))
        }

        private fun cards(prefix: String, count: Int) = (1..count).map { Flashcard("$prefix-$it?", "R") }
    }
}
