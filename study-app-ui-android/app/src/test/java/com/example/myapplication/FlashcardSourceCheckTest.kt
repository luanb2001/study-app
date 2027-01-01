package com.example.myapplication

import com.example.myapplication.feature.study.domain.FlashcardRefresh
import com.example.myapplication.feature.study.domain.FlashcardRefreshAction
import com.example.myapplication.feature.study.domain.FlashcardRefreshResult
import com.example.myapplication.feature.study.domain.FlashcardSourceCheck
import com.example.myapplication.feature.study.domain.FlashcardSourceState
import com.example.myapplication.feature.study.domain.NOTION_STATUS_CHECK_INTERVAL_MILLIS
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.NotionPageStatus
import com.example.myapplication.feature.study.domain.NotionPageStatusCache
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardSourceCheckTest {
    private val pageA = UUID.randomUUID().toString()
    private val pageB = UUID.randomUUID().toString()
    private val unlinked = UUID.randomUUID().toString()
    private val generatedAt = Instant.parse("2026-12-20T10:00:00Z")
    private val links = listOf(
        SubjectNotionSource("l1", "Astro", "c1", this.pageA, "Luas"),
        // The same page linked through a second account.
        SubjectNotionSource("l2", "Astro", "c2", this.pageA, "Luas"),
        SubjectNotionSource("l3", "Astro", "c1", this.pageB, "Anéis")
    )
    private val fromA = this.card("Quantas luas?", "Sete", this.pageA)
    private val fromB = this.card("Quantos anéis?", "Dois", this.pageB)
    private val byHand = StoredFlashcard("Astro", "Qual a cor?", "Azul")
    private val ofUnlinkedPage = this.card("Qual a órbita?", "Elíptica", this.unlinked)
    private val cards = listOf(this.fromA, this.fromB, this.byHand, this.ofUnlinkedPage)

    @Test
    fun asksOnlyAboutLinkedPagesThatSomeCardCameFrom() {
        assertEquals(
            listOf(NotionPageLink("c1", this.pageA), NotionPageLink("c2", this.pageA), NotionPageLink("c1", this.pageB)),
            FlashcardSourceCheck.pagesToCheck(this.cards, this.links)
        )
        assertTrue(FlashcardSourceCheck.pagesToCheck(listOf(this.byHand), this.links).isEmpty())
    }

    @Test
    fun marksOnlyGeneratedCardsWhosePageChangedOrCanNoLongerBeRead() {
        val statuses = listOf(
            // One account lost access, the other still reads the page and sees a later edit.
            NotionPageStatus("c1", this.pageA, false, null),
            NotionPageStatus("c2", this.pageA, true, Instant.parse("2026-12-21T09:00:00Z")),
            NotionPageStatus("c1", this.pageB, true, this.generatedAt),
            NotionPageStatus("c1", this.unlinked, true, Instant.parse("2026-12-22T09:00:00Z"))
        )

        val states = FlashcardSourceCheck.states(this.cards, this.links, statuses)

        assertEquals(
            mapOf(this.fromA.id to FlashcardSourceState.PAGE_CHANGED, this.fromB.id to FlashcardSourceState.CURRENT),
            states
        )

        val gone = FlashcardSourceCheck.states(
            this.cards, this.links, listOf(NotionPageStatus("c1", this.pageB, false, null))
        )
        assertEquals(mapOf(this.fromB.id to FlashcardSourceState.NO_ACCESS), gone)
    }

    @Test
    fun keptAndCorrectedCardsKeepTheirIdAndMoveToTheNewEditWhileABadCorrectionIsLeftOut() {
        val edited = Instant.parse("2026-12-21T09:00:00Z")
        val third = this.card("Qual o tamanho?", "Grande", this.pageA)
        val fourth = this.card("Qual o brilho?", "Fraco", this.pageA)
        val refresh = FlashcardRefresh(
            edited, listOf(
                FlashcardRefreshResult(this.fromA.id, FlashcardRefreshAction.UPDATE, "Quantas luas tem?", "Oito",
                    listOf("Sete", "Dez", "Doze")),
                FlashcardRefreshResult(third.id, FlashcardRefreshAction.KEEP),
                FlashcardRefreshResult(fourth.id, FlashcardRefreshAction.REMOVE),
                // Its answer repeats one of the wrong options.
                FlashcardRefreshResult(this.fromB.id, FlashcardRefreshAction.UPDATE, "Quantos anéis?", "Um",
                    listOf("Um", "Três", "Seis")),
                FlashcardRefreshResult(UUID.randomUUID().toString(), FlashcardRefreshAction.REMOVE)
            )
        )

        val changes = FlashcardSourceCheck.changes(listOf(this.fromA, this.fromB, third, fourth), refresh)

        assertEquals(3, changes.size)
        val corrected = checkNotNull(changes[0].replacement)
        assertEquals(this.fromA.id, corrected.id)
        assertEquals("Oito", corrected.answer)
        assertEquals(this.pageA, corrected.sourcePageId)
        assertEquals(edited, corrected.sourceEditedAt)
        assertEquals(third.copy(sourceEditedAt = edited), changes[1].replacement)
        assertNull(changes[2].replacement)
        assertEquals(fourth, changes[2].original)
    }

    @Test
    fun aCorrectedCardNeverKeepsTheExplanationsOfTheOldAnswer() {
        val edited = Instant.parse("2026-12-21T09:00:00Z")
        val explained = this.fromA.copy(wrongOptions = listOf("Um", "Três", "Seis"), explanations = listOf("a", "b", "c", "d"))
        val update = FlashcardRefreshResult(
            explained.id, FlashcardRefreshAction.UPDATE, "Quantas luas tem?", "Oito", listOf("Sete", "Dez", "Doze")
        )
        val corrected = { result: FlashcardRefreshResult ->
            FlashcardSourceCheck.changes(listOf(explained), FlashcardRefresh(edited, listOf(result))).single().replacement
        }

        assertEquals(emptyList<String>(), corrected(update)?.explanations)
        assertEquals(
            listOf("1", "2", "3", "4"), corrected(update.copy(explanations = listOf("1", "2", "3", "4")))?.explanations
        )
        assertEquals(
            explained.explanations, corrected(FlashcardRefreshResult(explained.id, FlashcardRefreshAction.KEEP))?.explanations
        )
    }

    @Test
    fun groupsTheChangedCardsByThePageToReadAgain() {
        val states = mapOf(this.fromA.id to FlashcardSourceState.PAGE_CHANGED, this.fromB.id to FlashcardSourceState.CURRENT)

        assertEquals(
            listOf(NotionPageLink("c1", this.pageA) to listOf(this.fromA)),
            FlashcardSourceCheck.refreshBatches(this.cards, this.links, states)
        )
    }

    @Test
    fun aPageCheckedWithinTheHourIsNotAskedAgain() {
        var now = 0L
        val cache = NotionPageStatusCache { now }
        val page = NotionPageLink("c1", this.pageA)
        val status = NotionPageStatus("c1", this.pageA, true, this.generatedAt)
        cache.remember(listOf(status))

        now = NOTION_STATUS_CHECK_INTERVAL_MILLIS - 1
        assertEquals(mapOf(page to status), cache.fresh(listOf(page)))

        now = NOTION_STATUS_CHECK_INTERVAL_MILLIS
        assertTrue(cache.fresh(listOf(page)).isEmpty())

        val reread = Instant.parse("2026-12-22T09:00:00Z")
        cache.pageRead(page, reread)
        assertEquals(reread, cache.fresh(listOf(page))[page]?.lastEditedTime)
    }

    private fun card(question: String, answer: String, pageId: String) =
        StoredFlashcard("Astro", question, answer, sourcePageId = pageId, sourceEditedAt = this.generatedAt)
}
