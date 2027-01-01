package com.example.myapplication.feature.study.data.remote

import com.example.myapplication.core.data.remote.StudyHttpClient
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationQuota
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardMaterialSize
import com.example.myapplication.feature.study.domain.FlashcardPart
import com.example.myapplication.feature.study.domain.FlashcardRefresh
import com.example.myapplication.feature.study.domain.FlashcardRefreshAction
import com.example.myapplication.feature.study.domain.FlashcardRefreshResult
import com.example.myapplication.feature.study.domain.FlashcardStudyMetadata
import com.example.myapplication.feature.study.domain.MAX_FLASHCARD_COUNT
import com.example.myapplication.feature.study.domain.MAX_GENERATION_PARTS
import com.example.myapplication.feature.study.domain.NotionAuthorization
import com.example.myapplication.feature.study.domain.NotionAuthorizationRequest
import com.example.myapplication.feature.study.domain.NotionAuthorizationStatus
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageReference
import com.example.myapplication.feature.study.domain.NotionPageStatus
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.areValidWrongOptions
import com.example.myapplication.feature.study.domain.model.isValidNotionSource
import com.example.myapplication.feature.study.domain.model.isValidShortAnswer
import com.example.myapplication.feature.study.domain.model.usableExplanations
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.time.Instant
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal class FlashcardApiClient(private val studyHttpClient: StudyHttpClient = StudyHttpClient()) {
    fun generateFlashcards(accessToken: String, request: FlashcardGenerationRequest): List<Flashcard> {
        // Linked Notion pages are enough to generate, even without studies with descriptions.
        val usesSavedStudies = request.studies.isNotEmpty() || request.notionPages.isNotEmpty()
        val payload = this.generationPayload(request, usesSavedStudies)
        val path = if (usesSavedStudies) {
            "/api/flashcards/generate-from-studies"
        } else {
            "/api/flashcards/generate"
        }
        return this.cards(
            JSONArray(this.studyHttpClient.request("POST", path, payload, accessToken, expectedStatus = HttpURLConnection.HTTP_OK))
        )
    }

    fun generatePart(accessToken: String, request: FlashcardGenerationRequest, part: Int, split: Boolean): FlashcardPart {
        val payload = JSONObject()
            .put("request", this.generationPayload(request, usesSavedStudies = true))
            .put("part", part)
            .put("split", split)
        val response = JSONObject(
            this.studyHttpClient.request(
                "POST", "/api/flashcards/generate-part", payload, accessToken, expectedStatus = HttpURLConnection.HTTP_OK
            )
        )
        val partCount = response.getInt("partCount")

        if (response.getInt("part") != part || partCount !in 1..MAX_GENERATION_PARTS) {
            throw JSONException("Invalid generation part.")
        }

        return FlashcardPart(this.cards(response.getJSONArray("cards")), part, partCount)
    }

    fun flashcardMaterialSize(accessToken: String, request: FlashcardGenerationRequest): FlashcardMaterialSize {
        val response = JSONObject(
            this.studyHttpClient.request(
                "POST", "/api/flashcards/material-size", this.generationPayload(request, usesSavedStudies = true),
                accessToken, expectedStatus = HttpURLConnection.HTTP_OK
            )
        )
        val estimatedCards = response.getInt("estimatedCards")
        val partCount = response.getInt("partCount")

        if (estimatedCards < 0 || partCount !in 1..MAX_GENERATION_PARTS) throw JSONException("Invalid material size.")

        return FlashcardMaterialSize(estimatedCards, partCount)
    }

    fun generationQuota(accessToken: String): FlashcardGenerationQuota {
        val response = JSONObject(
            this.studyHttpClient.request(
                "GET", "/api/flashcards/generation-quota", null, accessToken, expectedStatus = HttpURLConnection.HTTP_OK
            )
        )
        val dailyLimit = response.getInt("dailyLimit")
        val remaining = response.getInt("remaining")

        if (dailyLimit < 1 || remaining !in 0..dailyLimit) throw JSONException("Invalid generation quota.")

        return FlashcardGenerationQuota(remaining, dailyLimit)
    }

    private fun generationPayload(request: FlashcardGenerationRequest, usesSavedStudies: Boolean): JSONObject {
        val studyMetadata = this.studiesJson(request.studies)
        val payload = if (usesSavedStudies) {
            JSONObject()
                .put("subject", request.subject)
                .put("studies", studyMetadata)
                .put("notionPageIds", JSONArray(request.notionPageIds))
                .apply {

                    if (request.notionPageIds.isNotEmpty()) {
                        put("notionConnectionId", request.notionConnectionId)
                    }

                    if (request.notionPages.isNotEmpty()) {
                        put("notionPages", this@FlashcardApiClient.notionPagesJson(request.notionPages))
                    }

                }
        } else {
            JSONObject()
                .put("subject", request.subject)
                .put("studySummaries", JSONArray(request.studySummaries))
        }
        return payload.put("cardCount", request.cardCount).put("previousQuestions", JSONArray(request.previousQuestions))
    }

    fun completeWrongOptions(
        accessToken: String, subject: String, cards: List<Flashcard>, studies: List<FlashcardStudyMetadata>,
        notionPages: List<NotionPageLink> = emptyList()
    ): List<Flashcard> {
        val payload = JSONObject()
            .put("subject", subject)
            .put("cards", JSONArray().apply {
                cards.forEach { put(JSONObject().put("question", it.question).put("answer", it.answer)) }
            })
            .put("studies", this.studiesJson(studies))
            .apply { if (notionPages.isNotEmpty()) put("notionPages", this@FlashcardApiClient.notionPagesJson(notionPages)) }

        return this.cards(
            JSONArray(
                this.studyHttpClient.request(
                    "POST", "/api/flashcards/wrong-options", payload, accessToken,
                    expectedStatus = HttpURLConnection.HTTP_OK
                )
            )
        )
    }

    private fun notionPagesJson(pages: List<NotionPageLink>) = JSONArray().apply {
        pages.forEach { put(JSONObject().put("connectionId", it.connectionId).put("pageId", it.pageId)) }
    }

    private fun studiesJson(studies: List<FlashcardStudyMetadata>) = JSONArray().apply {

        studies.forEach { study ->
            put(
                JSONObject()
                    .put("date", study.date.toString())
                    .put("description", study.description)
                    .put("durationMinutes", study.durationMinutes)
                    .put("sessionCount", study.sessionCount)
            )
        }

    }

    private fun cards(response: JSONArray): List<Flashcard> {

        if (response.length() > MAX_FLASHCARD_COUNT) throw JSONException("Too many flashcards.")

        return (0 until response.length()).map { index ->
            val card = response.getJSONObject(index)
            val question = card.get("question") as? String
            val answer = card.get("answer") as? String
            val options = card.optJSONArray("wrongOptions") ?: JSONArray()
            val wrongOptions = (0 until options.length()).map {
                options.get(it) as? String ?: throw JSONException("Invalid flashcard option.")
            }

            val shortAnswer = if (card.isNull("shortAnswer")) {
                null
            } else {
                card.get("shortAnswer") as? String ?: throw JSONException("Invalid short answer.")
            }

            if (question.isNullOrBlank() || question.length > 500 || '\u0000' in question ||
                answer.isNullOrBlank() || answer.length > 2_000 || '\u0000' in answer ||
                !isValidShortAnswer(shortAnswer) || !areValidWrongOptions(answer, wrongOptions, shortAnswer)
            ) {
                throw JSONException("Invalid flashcard.")
            }

            val (sourcePageId, sourceEditedAt) = this.source(card)
            Flashcard(
                question, answer, wrongOptions, shortAnswer, sourcePageId, sourceEditedAt, this.explanations(card, wrongOptions)
            )
        }
    }

    private fun explanations(card: JSONObject, wrongOptions: List<String>): List<String> {
        val texts = card.optJSONArray("explanations") ?: return emptyList()

        return usableExplanations(wrongOptions, (0 until texts.length()).map { texts.opt(it) as? String ?: "" })
    }

    private fun source(card: JSONObject): Pair<String?, Instant?> {

        if (card.isNull("sourcePageId") || card.isNull("sourceEditedAt")) return null to null

        val pageId = card.get("sourcePageId") as? String
        val editedAt = (card.get("sourceEditedAt") as? String)?.let { runCatching { Instant.parse(it) }.getOrNull() }

        return if (isValidNotionSource(pageId, editedAt)) pageId to editedAt else null to null
    }

    fun notionPageStatus(accessToken: String, pages: List<NotionPageLink>): List<NotionPageStatus> {
        val response = JSONArray(
            this.studyHttpClient.request(
                "POST", "/api/notion/pages/status", JSONObject().put("pages", this.notionPagesJson(pages)),
                accessToken, expectedStatus = HttpURLConnection.HTTP_OK
            )
        )

        return (0 until response.length()).map { index ->
            val status = response.getJSONObject(index)
            val lastEditedTime = if (status.isNull("lastEditedTime")) null else Instant.parse(status.getString("lastEditedTime"))
            NotionPageStatus(
                connectionId = status.getString("connectionId"),
                pageId = status.getString("pageId"),
                available = status.getBoolean("available") && lastEditedTime != null,
                lastEditedTime = lastEditedTime
            )
        }
    }

    fun refreshFlashcards(
        accessToken: String, subject: String, page: NotionPageLink, cards: List<StoredFlashcard>
    ): FlashcardRefresh {
        val payload = JSONObject()
            .put("subject", subject)
            .put("page", JSONObject().put("connectionId", page.connectionId).put("pageId", page.pageId))
            .put("cards", JSONArray().apply {
                cards.forEach { put(JSONObject().put("id", it.id).put("question", it.question).put("answer", it.answer)) }
            })
        val response = JSONObject(
            this.studyHttpClient.request(
                "POST", "/api/flashcards/refresh", payload, accessToken, expectedStatus = HttpURLConnection.HTTP_OK
            )
        )
        val items = response.getJSONArray("cards")

        if (items.length() > cards.size) throw JSONException("Too many refreshed cards.")

        val results = (0 until items.length()).map { index -> this.refreshResult(items.getJSONObject(index)) }
        return FlashcardRefresh(Instant.parse(response.getString("pageEditedAt")), results)
    }

    private fun refreshResult(item: JSONObject): FlashcardRefreshResult {
        val action = FlashcardRefreshAction.valueOf(item.getString("action"))
        val options = item.optJSONArray("wrongOptions") ?: JSONArray()
        val wrongOptions = (0 until options.length()).map { options.getString(it) }

        return FlashcardRefreshResult(
            cardId = item.getString("id"),
            action = action,
            question = if (item.isNull("question")) null else item.getString("question"),
            answer = if (item.isNull("answer")) null else item.getString("answer"),
            wrongOptions = wrongOptions,
            shortAnswer = if (item.isNull("shortAnswer")) null else item.getString("shortAnswer"),
            explanations = this.explanations(item, wrongOptions)
        )
    }

    fun notionConnections(accessToken: String): List<NotionConnection> {
        val response = JSONArray(
            this.studyHttpClient.request(
                "GET", "/api/notion/connections", null, accessToken,
                expectedStatus = HttpURLConnection.HTTP_OK
            )
        )

        return (0 until response.length()).map { index ->
            val connection = response.getJSONObject(index)
            NotionConnection(
                id = connection.getString("id"),
                workspaceName = connection.getString("workspaceName"),
                ownerName = connection.getString("ownerName"),
                ownerEmail = connection.getString("ownerEmail")
            )
        }
    }

    fun startNotionAuthorization(accessToken: String): NotionAuthorizationRequest {
        val response = JSONObject(
            this.studyHttpClient.request(
                "POST", "/api/notion/oauth/authorize", JSONObject(), accessToken,
                expectedStatus = HttpURLConnection.HTTP_OK
            )
        )
        val url = response.getString("authorizationUrl")

        if (!url.startsWith(NOTION_AUTHORIZATION_URL)) throw JSONException("Unexpected authorization URL.")

        return NotionAuthorizationRequest(url, response.getString("state"))
    }

    fun notionAuthorization(accessToken: String, state: String): NotionAuthorization {
        val response = JSONObject(
            this.studyHttpClient.request(
                "GET", "/api/notion/oauth/status?state=${URLEncoder.encode(state, "UTF-8")}", null, accessToken,
                expectedStatus = HttpURLConnection.HTTP_OK
            )
        )
        val status = when (response.getString("status")) {
            "PENDING", "PROCESSING" -> NotionAuthorizationStatus.PENDING
            "CONNECTED" -> NotionAuthorizationStatus.CONNECTED
            "CANCELLED" -> NotionAuthorizationStatus.CANCELLED
            "EXPIRED" -> NotionAuthorizationStatus.EXPIRED
            else -> NotionAuthorizationStatus.FAILED
        }
        val connectionId = if (response.isNull("connectionId")) null else response.getString("connectionId")
        return NotionAuthorization(status, connectionId)
    }

    fun disconnectNotion(accessToken: String, connectionId: String) {
        this.studyHttpClient.request(
            "DELETE", "/api/notion/connections/${URLEncoder.encode(connectionId, "UTF-8")}", null, accessToken,
            expectedStatus = HttpURLConnection.HTTP_NO_CONTENT
        )
    }

    fun searchNotionPages(accessToken: String, connectionId: String, query: String): List<NotionPageReference> {
        val response = JSONArray(
            this.studyHttpClient.request(
                "POST", "/api/notion/pages/search",
                JSONObject().put("connectionId", connectionId).put("query", query), accessToken,
                expectedStatus = HttpURLConnection.HTTP_OK
            )
        )

        return (0 until response.length()).map { index ->
            val page = response.getJSONObject(index)
            NotionPageReference(
                id = page.getString("pageId"),
                title = page.getString("title"),
                url = page.getString("url"),
                lastEditedTime = page.getString("lastEditedTime")
            )
        }
    }

    fun previewNotionPages(
        accessToken: String, connectionId: String, pageIds: List<String>
    ): List<NotionPagePreview> {
        val response = JSONArray(
            this.studyHttpClient.request(
                "POST",
                "/api/notion/pages/preview",
                JSONObject().put("connectionId", connectionId).put("pageIds", JSONArray(pageIds)),
                accessToken,
                expectedStatus = HttpURLConnection.HTTP_OK
            )
        )

        return (0 until response.length()).map { index ->
            val page = response.getJSONObject(index)
            NotionPagePreview(
                id = page.getString("pageId"),
                title = page.getString("title"),
                url = page.getString("url"),
                content = page.getString("content"),
                truncated = page.getBoolean("truncated")
            )
        }
    }

    private companion object {
        const val NOTION_AUTHORIZATION_URL = "https://api.notion.com/v1/oauth/authorize?"
    }
}
