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
import java.io.IOException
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
) : FlashcardGenerator {
    private val generationMutex = Mutex()
    private var retryAtMillis = 0L

    override suspend fun generate(request: FlashcardGenerationRequest) = withContext(Dispatchers.IO) {
        this@RemoteFlashcardGenerator.generationMutex.withLock {
            try {
                Result.success(this@RemoteFlashcardGenerator.requestCards(request))
            } catch (failure: StudyApiException) {
                Result.failure(this@RemoteFlashcardGenerator.generationFailure(failure))
            } catch (failure: FlashcardGenerationFailure) {
                Result.failure(failure)
            } catch (_: IOException) {
                Result.failure(FlashcardGenerationFailure(FlashcardGenerationError.CONNECTION))
            } catch (_: JSONException) {
                Result.failure(FlashcardGenerationFailure(FlashcardGenerationError.REMOTE))
            }
        }
    }

    private suspend fun requestCards(request: FlashcardGenerationRequest): List<Flashcard> {
        val session = this.loadSession()
        val deadline = this.retryAtMillis

        if (SystemClock.elapsedRealtime() < deadline) {
            throw FlashcardGenerationFailure(FlashcardGenerationError.QUOTA, deadline)
        }

        val cards = try {
            this.flashcardApiClient.generateFlashcards(session.accessToken, request)
        } catch (failure: StudyApiException) {

            if (failure.statusCode != 401) throw failure

            currentCoroutineContext().ensureActive()
            val refreshed = this.refreshSession(session)
            currentCoroutineContext().ensureActive()
            try {
                this.flashcardApiClient.generateFlashcards(refreshed.accessToken, request)
            } catch (retryFailure: StudyApiException) {

                if (retryFailure.statusCode == 401) this.accountSessionStore.requireNewLogin(refreshed)

                throw retryFailure
            }
        }
        this.loadSession()
        return cards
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

    private fun generationFailure(failure: StudyApiException): FlashcardGenerationFailure {

        if (failure.statusCode == 429) {
            val seconds = failure.retryAfter?.toIntOrNull()?.takeIf { it >= 0 } ?: 60
            this.retryAtMillis = SystemClock.elapsedRealtime() + seconds * 1_000L
            return FlashcardGenerationFailure(FlashcardGenerationError.QUOTA, this.retryAtMillis)
        }

        val reason = if (failure.statusCode == 401) FlashcardGenerationError.SESSION else FlashcardGenerationError.REMOTE
        return FlashcardGenerationFailure(reason)
    }
}
