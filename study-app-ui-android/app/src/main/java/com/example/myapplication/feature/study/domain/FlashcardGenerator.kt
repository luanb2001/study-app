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
const val MAX_PREVIOUS_QUESTIONS = 40

data class FlashcardGenerationRequest(
    val subject: String,
    val studySummaries: List<String>,
    val studies: List<FlashcardStudyMetadata> = emptyList(),
    val notionConnectionId: String? = null,
    val notionPageIds: List<String> = emptyList(),
    val cardCount: Int = DEFAULT_FLASHCARD_COUNT,
    val previousQuestions: List<String> = emptyList(),
    val notionPages: List<NotionPageLink> = emptyList(),
    val plan: FlashcardGenerationPlan? = null
)

data class NotionPageLink(val connectionId: String, val pageId: String)

data class FlashcardStudyMetadata(
    val date: LocalDate,
    val description: String,
    val durationMinutes: Int,
    val sessionCount: Int
)

data class Flashcard(
    val question: String,
    val answer: String,
    val wrongOptions: List<String> = emptyList(),
    val shortAnswer: String? = null,
    val sourcePageId: String? = null,
    val sourceEditedAt: Instant? = null,
    val explanations: List<String> = emptyList()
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

    fun cachedNotionConnections(): List<NotionConnection>? = null

    suspend fun startNotionAuthorization(): Result<NotionAuthorizationRequest>

    suspend fun notionAuthorization(state: String): Result<NotionAuthorization>

    suspend fun disconnectNotion(connectionId: String): Result<Unit>

    suspend fun searchNotionPages(connectionId: String, query: String): Result<List<NotionPageReference>>

    suspend fun previewNotionPages(connectionId: String, pageIds: List<String>): Result<List<NotionPagePreview>>

    suspend fun notionPageStatus(pages: List<NotionPageLink>): Result<List<NotionPageStatus>> =
        Result.failure(UnsupportedOperationException("Sem consulta de páginas."))
}

interface FlashcardGenerator {
    suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>>

    suspend fun completeWrongOptions(
        subject: String, cards: List<Flashcard>, studies: List<FlashcardStudyMetadata>,
        notionPages: List<NotionPageLink> = emptyList()
    ): Result<List<Flashcard>> = Result.failure(UnsupportedOperationException("Sem geração de alternativas."))

    suspend fun generatePart(
        request: FlashcardGenerationRequest, part: Int, split: Boolean
    ): Result<FlashcardPart> = Result.failure(UnsupportedOperationException("Sem geração por partes."))

    suspend fun flashcardMaterialSize(request: FlashcardGenerationRequest): Result<FlashcardMaterialSize> =
        Result.failure(UnsupportedOperationException("Sem estimativa do conteúdo."))

    suspend fun generationQuota(): Result<FlashcardGenerationQuota> =
        Result.failure(UnsupportedOperationException("Sem consulta da cota."))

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
