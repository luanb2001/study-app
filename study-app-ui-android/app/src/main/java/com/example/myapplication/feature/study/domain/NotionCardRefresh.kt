package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.domain.model.areValidWrongOptions
import com.example.myapplication.feature.study.domain.model.isValidShortAnswer
import com.example.myapplication.feature.study.domain.model.usableExplanations
import java.time.Instant

const val MAX_NOTION_STATUS_PAGES = 20
const val MAX_REFRESHED_FLASHCARDS = MAX_FLASHCARD_COUNT

const val NOTION_STATUS_CHECK_INTERVAL_MILLIS = 60 * 60 * 1_000L

data class NotionPageStatus(
    val connectionId: String,
    val pageId: String,
    val available: Boolean,
    val lastEditedTime: Instant?
)

enum class FlashcardRefreshAction {
    KEEP, UPDATE, REMOVE
}

data class FlashcardRefreshResult(
    val cardId: String,
    val action: FlashcardRefreshAction,
    val question: String? = null,
    val answer: String? = null,
    val wrongOptions: List<String> = emptyList(),
    val shortAnswer: String? = null,
    val explanations: List<String> = emptyList()
)

data class FlashcardRefresh(val pageEditedAt: Instant, val results: List<FlashcardRefreshResult>)

/** A null [replacement] removes the card. Applied only while the card is still [original]. */
data class FlashcardRefreshChange(
    val original: StoredFlashcard,
    val replacement: StoredFlashcard?,
    val pageEditedAt: Instant? = replacement?.sourceEditedAt
) {
    val keepsContent: Boolean
        get() = this.replacement != null && this.replacement.copy(sourceEditedAt = this.original.sourceEditedAt) == this.original

    fun declined(): FlashcardRefreshChange =
        FlashcardRefreshChange(this.original, this.original.copy(sourceEditedAt = this.pageEditedAt ?: this.original.sourceEditedAt))
}

enum class FlashcardSourceState {
    CURRENT, PAGE_CHANGED, NO_ACCESS
}

object FlashcardSourceCheck {

    fun pagesToCheck(cards: List<StoredFlashcard>, links: List<SubjectNotionSource>): List<NotionPageLink> {
        val sourcePages = cards.filter { it.hasNotionSource }.mapNotNull { it.sourcePageId }.toSet()

        return links.filter { it.pageId in sourcePages }
            .map { NotionPageLink(it.connectionId, it.pageId) }
            .distinct()
            .take(MAX_NOTION_STATUS_PAGES)
    }

    fun states(
        cards: List<StoredFlashcard>, links: List<SubjectNotionSource>, statuses: List<NotionPageStatus>
    ): Map<String, FlashcardSourceState> {
        val linkedPages = links.map { it.pageId }.toSet()
        // The same page may be linked through two accounts; one that still reads it is enough.
        val byPage = statuses.filter { it.pageId in linkedPages }.groupBy { it.pageId }
        val states = mutableMapOf<String, FlashcardSourceState>()

        for (card in cards) {
            val editedAt = card.sourceEditedAt ?: continue
            val pageStatuses = byPage[card.sourcePageId] ?: continue
            val available = pageStatuses.firstOrNull { it.available && it.lastEditedTime != null }

            states[card.id] = when {
                available == null -> FlashcardSourceState.NO_ACCESS
                checkNotNull(available.lastEditedTime).isAfter(editedAt) -> FlashcardSourceState.PAGE_CHANGED
                else -> FlashcardSourceState.CURRENT
            }
        }

        return states
    }

    fun refreshBatches(
        cards: List<StoredFlashcard>, links: List<SubjectNotionSource>, states: Map<String, FlashcardSourceState>
    ): List<Pair<NotionPageLink, List<StoredFlashcard>>> {
        val changed = cards.filter { states[it.id] == FlashcardSourceState.PAGE_CHANGED }

        return changed.groupBy { it.sourcePageId }.flatMap { (pageId, pageCards) ->
            val link = links.firstOrNull { it.pageId == pageId } ?: return@flatMap emptyList()
            pageCards.chunked(MAX_REFRESHED_FLASHCARDS).map { NotionPageLink(link.connectionId, link.pageId) to it }
        }
    }

    fun changes(cards: List<StoredFlashcard>, refresh: FlashcardRefresh): List<FlashcardRefreshChange> {
        val byId = cards.associateBy { it.id }

        return refresh.results.mapNotNull { result ->
            val card = byId[result.cardId] ?: return@mapNotNull null

            when (result.action) {
                FlashcardRefreshAction.KEEP ->
                    FlashcardRefreshChange(card, card.copy(sourceEditedAt = refresh.pageEditedAt))
                FlashcardRefreshAction.REMOVE -> FlashcardRefreshChange(card, null, refresh.pageEditedAt)
                FlashcardRefreshAction.UPDATE -> this.corrected(card, result, refresh.pageEditedAt)
                    ?.let { FlashcardRefreshChange(card, it) }
            }

        }
    }

    private fun corrected(
        card: StoredFlashcard, result: FlashcardRefreshResult, pageEditedAt: Instant
    ): StoredFlashcard? {
        val question = result.question?.trim() ?: return null
        val answer = result.answer?.trim() ?: return null
        val wrongOptions = result.wrongOptions.map { it.trim() }
        val shortAnswer = result.shortAnswer?.trim()

        if (!isValidShortAnswer(shortAnswer) || !areValidWrongOptions(answer, wrongOptions, shortAnswer)) return null

        val updated = card.copy(
            question = question, answer = answer, wrongOptions = wrongOptions, shortAnswer = shortAnswer,
            sourceEditedAt = pageEditedAt, explanations = usableExplanations(wrongOptions, result.explanations)
        )
        return updated.takeIf { it.isValid() }
    }
}

/** Kept only in memory: nothing about Notion may be written to the device. */
class NotionPageStatusCache(private val nowMillis: () -> Long) {
    private val statuses = mutableMapOf<NotionPageLink, Pair<NotionPageStatus, Long>>()

    @Synchronized
    fun fresh(pages: List<NotionPageLink>): Map<NotionPageLink, NotionPageStatus> {
        val now = this.nowMillis()

        return pages.mapNotNull { page ->
            this.statuses[page]?.takeIf { (_, checkedAt) -> now - checkedAt < NOTION_STATUS_CHECK_INTERVAL_MILLIS }
                ?.let { page to it.first }
        }.toMap()
    }

    @Synchronized
    fun remember(statuses: List<NotionPageStatus>) {
        val now = this.nowMillis()

        for (status in statuses) {
            this.statuses[NotionPageLink(status.connectionId, status.pageId)] = status to now
        }

    }

    @Synchronized
    fun pageRead(page: NotionPageLink, editedAt: Instant) {
        this.statuses[page] = NotionPageStatus(page.connectionId, page.pageId, true, editedAt) to this.nowMillis()
    }
}
