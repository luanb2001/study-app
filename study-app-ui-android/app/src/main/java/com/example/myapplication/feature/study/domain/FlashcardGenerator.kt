package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import java.time.Instant
import java.time.LocalDate

const val MAX_FLASHCARD_STUDIES = 100
const val MAX_FLASHCARD_SOURCE_CHARACTERS = 8_000
const val DEFAULT_FLASHCARD_COUNT = 10
const val MAX_FLASHCARD_COUNT = 20
const val MAX_NOTION_FLASHCARD_PAGES = 5
const val MAX_NOTION_CONNECTIONS = 10
/** The server accepts this many questions already made, so a new generation does not repeat them. */
const val MAX_PREVIOUS_QUESTIONS = 40

data class FlashcardGenerationRequest(
    val subject: String,
    val studySummaries: List<String>,
    val studies: List<FlashcardStudyMetadata> = emptyList(),
    val notionConnectionId: String? = null,
    val notionPageIds: List<String> = emptyList(),
    val cardCount: Int = DEFAULT_FLASHCARD_COUNT,
    val previousQuestions: List<String> = emptyList(),
    /** Pages linked to the subject, possibly of several accounts. */
    val notionPages: List<NotionPageLink> = emptyList(),
    /** How many questions to make; null keeps a single generation of [cardCount]. */
    val plan: FlashcardGenerationPlan? = null
)

/** A Notion page and the connected account that reads it. */
data class NotionPageLink(val connectionId: String, val pageId: String)

data class FlashcardStudyMetadata(
    val date: LocalDate,
    val description: String,
    val durationMinutes: Int,
    val sessionCount: Int
)

/**
 * [wrongOptions] are the three wrong choices of a multiple-choice question, when the card has them.
 * [shortAnswer] is the right choice when [answer] is too long to be one.
 */
data class Flashcard(
    val question: String,
    val answer: String,
    val wrongOptions: List<String> = emptyList(),
    val shortAnswer: String? = null,
    /** The page a card generated from Notion came from, and when it had last been edited. */
    val sourcePageId: String? = null,
    val sourceEditedAt: Instant? = null
)

data class NotionConnection(
    val id: String,
    val workspaceName: String,
    val ownerName: String,
    val ownerEmail: String
)

data class NotionAuthorizationRequest(val url: String, val state: String)

enum class NotionAuthorizationStatus {
    PENDING, CONNECTED, CANCELLED, EXPIRED, FAILED
}

data class NotionAuthorization(val status: NotionAuthorizationStatus, val connectionId: String?)

data class NotionPageReference(
    val id: String,
    val title: String,
    val url: String,
    val lastEditedTime: String
)

data class NotionPagePreview(
    val id: String,
    val title: String,
    val url: String,
    val content: String,
    val truncated: Boolean
)

interface NotionPageSourceProvider {
    suspend fun notionConnections(): Result<List<NotionConnection>>

    /** The last list [notionConnections] returned in this session, to show while offline; null if none yet. */
    fun cachedNotionConnections(): List<NotionConnection>? = null

    suspend fun startNotionAuthorization(): Result<NotionAuthorizationRequest>

    suspend fun notionAuthorization(state: String): Result<NotionAuthorization>

    suspend fun disconnectNotion(connectionId: String): Result<Unit>

    suspend fun searchNotionPages(connectionId: String, query: String): Result<List<NotionPageReference>>

    suspend fun previewNotionPages(connectionId: String, pageIds: List<String>): Result<List<NotionPagePreview>>

    /** When each page was last edited, without reading its text or using Gemini. */
    suspend fun notionPageStatus(pages: List<NotionPageLink>): Result<List<NotionPageStatus>> =
        Result.failure(UnsupportedOperationException("Sem consulta de páginas."))
}

interface FlashcardGenerator {
    suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>>

    /**
     * Writes three wrong options for saved [cards] that have none. The result holds only the cards that got
     * them; the others keep being reviewed by revealing the answer.
     */
    suspend fun completeWrongOptions(
        subject: String, cards: List<Flashcard>, studies: List<FlashcardStudyMetadata>,
        notionPages: List<NotionPageLink> = emptyList()
    ): Result<List<Flashcard>> = Result.failure(UnsupportedOperationException("Sem geração de alternativas."))

    /**
     * One call of a generation made in parts. With [split], the material is divided into parts and only part
     * [part] is used; otherwise the whole material is used again for more questions.
     */
    suspend fun generatePart(
        request: FlashcardGenerationRequest, part: Int, split: Boolean
    ): Result<FlashcardPart> = Result.failure(UnsupportedOperationException("Sem geração por partes."))

    /** How much the material of [request] holds, read on the server without Gemini. */
    suspend fun flashcardMaterialSize(request: FlashcardGenerationRequest): Result<FlashcardMaterialSize> =
        Result.failure(UnsupportedOperationException("Sem estimativa do conteúdo."))

    /** How many generations the server can still make today. */
    suspend fun generationQuota(): Result<FlashcardGenerationQuota> =
        Result.failure(UnsupportedOperationException("Sem consulta da cota."))

    /** Checks cards made from [page] against its current text. Nothing is saved until the person confirms. */
    suspend fun refreshFlashcards(
        subject: String, page: NotionPageLink, cards: List<StoredFlashcard>
    ): Result<FlashcardRefresh> = Result.failure(UnsupportedOperationException("Sem atualização de cartões."))
}

internal enum class FlashcardGenerationError {
    CONNECTION, QUOTA, SESSION, REMOTE, NOTION_RECONNECT, NOTION_MISSING
}

internal class FlashcardGenerationFailure(
    val reason: FlashcardGenerationError,
    val retryAtMillis: Long = 0
) : Exception()
