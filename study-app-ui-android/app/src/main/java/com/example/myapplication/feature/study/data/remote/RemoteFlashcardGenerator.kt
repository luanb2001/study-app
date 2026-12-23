package com.example.myapplication.feature.study.data.remote

import android.os.SystemClock
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.core.data.remote.StudyApiException
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardStudyMetadata
import com.example.myapplication.feature.study.domain.NotionAuthorization
import com.example.myapplication.feature.study.domain.NotionAuthorizationRequest
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageReference
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException

internal class RemoteFlashcardGenerator(
    private val accountId: String,
    private val accountSessionStore: AccountSessionStore,
    private val studyApiClient: StudyApiClient = StudyApiClient(),
    private val flashcardApiClient: FlashcardApiClient = FlashcardApiClient()
) : FlashcardGenerator, NotionPageSourceProvider {
    private val generationMutex = Mutex()
    // Kept in memory only, for this account; nothing about Notion is written to the device.
    @Volatile private var lastNotionConnections: List<NotionConnection>? = null
    private var retryAtMillis = 0L

    override suspend fun generate(request: FlashcardGenerationRequest) = withContext(Dispatchers.IO) {
        this@RemoteFlashcardGenerator.generationMutex.withLock {
            try {
                Result.success(this@RemoteFlashcardGenerator.requestCards(request))
            } catch (failure: StudyApiException) {
                Result.failure(this@RemoteFlashcardGenerator.generationFailure(failure, request))
            } catch (failure: FlashcardGenerationFailure) {
                Result.failure(failure)
            } catch (_: IOException) {
                Result.failure(FlashcardGenerationFailure(FlashcardGenerationError.CONNECTION))
            } catch (_: JSONException) {
                Result.failure(FlashcardGenerationFailure(FlashcardGenerationError.REMOTE))
            }
        }
    }

    override suspend fun completeWrongOptions(
        subject: String, cards: List<Flashcard>, studies: List<FlashcardStudyMetadata>,
        notionPages: List<NotionPageLink>
    ) = withContext(Dispatchers.IO) {
        this@RemoteFlashcardGenerator.generationMutex.withLock {
            try {
                Result.success(
                    // An optional extra never ends the session: a server without this route may answer 401.
                    this@RemoteFlashcardGenerator.withAuthenticatedSession(signsOutWhenRejected = false) { accessToken ->
                        this@RemoteFlashcardGenerator.flashcardApiClient.completeWrongOptions(
                            accessToken, subject, cards, studies, notionPages
                        )
                    }
                )
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                // Without options the card is still reviewed, so a failure here never blocks generation.
                Result.failure(failure)
            }
        }
    }

    override suspend fun notionConnections(): Result<List<NotionConnection>> =
        this.notionRequest(this.flashcardApiClient::notionConnections).onSuccess { this.lastNotionConnections = it }

    override fun cachedNotionConnections(): List<NotionConnection>? = this.lastNotionConnections

    override suspend fun startNotionAuthorization(): Result<NotionAuthorizationRequest> =
        this.notionRequest(this.flashcardApiClient::startNotionAuthorization)

    override suspend fun notionAuthorization(state: String): Result<NotionAuthorization> =
        this.notionRequest { accessToken ->
            this.flashcardApiClient.notionAuthorization(accessToken, state)
        }

    override suspend fun disconnectNotion(connectionId: String): Result<Unit> =
        this.notionRequest { accessToken ->
            try {
                this.flashcardApiClient.disconnectNotion(accessToken, connectionId)
            } catch (failure: StudyApiException) {

                // A repeated removal finds nothing left to disconnect.
                if (failure.statusCode != 404) throw failure

            }
        }.onSuccess {
            this.lastNotionConnections = this.lastNotionConnections?.filterNot { it.id == connectionId }
        }

    override suspend fun searchNotionPages(
        connectionId: String, query: String
    ): Result<List<NotionPageReference>> =
        this.notionRequest { accessToken ->
            this.flashcardApiClient.searchNotionPages(accessToken, connectionId, query)
        }

    override suspend fun previewNotionPages(
        connectionId: String, pageIds: List<String>
    ): Result<List<NotionPagePreview>> =
        this.notionRequest { accessToken ->
            this.flashcardApiClient.previewNotionPages(accessToken, connectionId, pageIds)
        }

    private suspend fun requestCards(request: FlashcardGenerationRequest): List<Flashcard> {
        val deadline = this.retryAtMillis

        if (SystemClock.elapsedRealtime() < deadline) {
            throw FlashcardGenerationFailure(FlashcardGenerationError.QUOTA, deadline)
        }

        return this.withAuthenticatedSession { accessToken ->
            this.flashcardApiClient.generateFlashcards(accessToken, request)
        }
    }

    private suspend fun <T> notionRequest(request: (String) -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(this@RemoteFlashcardGenerator.withAuthenticatedSession(request = request))
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: StudyApiException) {
            Result.failure(
                FlashcardGenerationFailure(this@RemoteFlashcardGenerator.notionReason(failure.statusCode))
            )
        } catch (failure: FlashcardGenerationFailure) {
            Result.failure(failure)
        } catch (_: IOException) {
            Result.failure(FlashcardGenerationFailure(FlashcardGenerationError.CONNECTION))
        } catch (_: JSONException) {
            Result.failure(FlashcardGenerationFailure(FlashcardGenerationError.REMOTE))
        }
    }

    private suspend fun <T> withAuthenticatedSession(
        signsOutWhenRejected: Boolean = true,
        request: (String) -> T
    ): T {
        val session = this.loadSession()
        val result = try {
            request(session.accessToken)
        } catch (failure: StudyApiException) {

            if (failure.statusCode != 401) throw failure

            currentCoroutineContext().ensureActive()
            val refreshed = this.refreshSession(session)
            currentCoroutineContext().ensureActive()
            try {
                request(refreshed.accessToken)
            } catch (retryFailure: StudyApiException) {

                if (retryFailure.statusCode == 401 && signsOutWhenRejected) {
                    this.accountSessionStore.requireNewLogin(refreshed)
                }

                throw retryFailure
            }
        }

        this.loadSession()
        return result
    }

    private fun loadSession(): AccountSession =
        this.accountSessionStore.load()?.takeIf { it.accountId == this.accountId }
            ?: throw FlashcardGenerationFailure(FlashcardGenerationError.SESSION)

    private suspend fun refreshSession(rejected: AccountSession): AccountSession {
        val current = this.loadSession()

        if (current != rejected) return current

        val renewed = try {
            this.accountSessionStore.renew(current, this.studyApiClient::refresh)
        } catch (failure: StudyApiException) {

            if (failure.statusCode == 401) this.accountSessionStore.requireNewLogin(current)

            throw failure
        }
        return renewed ?: this.loadSession().takeIf { it != current }
            ?: throw FlashcardGenerationFailure(FlashcardGenerationError.SESSION)
    }

    private fun notionReason(statusCode: Int): FlashcardGenerationError = when (statusCode) {
        401 -> FlashcardGenerationError.SESSION
        404 -> FlashcardGenerationError.NOTION_MISSING
        409 -> FlashcardGenerationError.NOTION_RECONNECT
        else -> FlashcardGenerationError.REMOTE
    }

    private fun generationFailure(
        failure: StudyApiException, request: FlashcardGenerationRequest
    ): FlashcardGenerationFailure {

        if (failure.statusCode == 429) {
            val seconds = failure.retryAfter?.toIntOrNull()?.takeIf { it >= 0 } ?: 60
            this.retryAtMillis = SystemClock.elapsedRealtime() + seconds * 1_000L
            return FlashcardGenerationFailure(FlashcardGenerationError.QUOTA, this.retryAtMillis)
        }

        val reason = when {
            request.notionPageIds.isNotEmpty() -> this.notionReason(failure.statusCode)
            failure.statusCode == 401 -> FlashcardGenerationError.SESSION
            else -> FlashcardGenerationError.REMOTE
        }
        return FlashcardGenerationFailure(reason)
    }
}
