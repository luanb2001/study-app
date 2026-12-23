package com.example.myapplication.feature.study.data.remote

import com.example.myapplication.core.data.remote.StudyHttpClient
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.model.areValidWrongOptions
import com.example.myapplication.feature.study.domain.model.isValidShortAnswer
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardStudyMetadata
import com.example.myapplication.feature.study.domain.MAX_FLASHCARD_COUNT
import com.example.myapplication.feature.study.domain.NotionAuthorization
import com.example.myapplication.feature.study.domain.NotionAuthorizationRequest
import com.example.myapplication.feature.study.domain.NotionAuthorizationStatus
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageReference
import java.net.HttpURLConnection
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal class FlashcardApiClient(private val studyHttpClient: StudyHttpClient = StudyHttpClient()) {
    fun generateFlashcards(accessToken: String, request: FlashcardGenerationRequest): List<Flashcard> {
        val studyMetadata = this.studiesJson(request.studies)
        // Linked Notion pages are enough to generate, even without studies with descriptions.
        val usesSavedStudies = request.studies.isNotEmpty() || request.notionPages.isNotEmpty()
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
        payload.put("cardCount", request.cardCount).put("previousQuestions", JSONArray(request.previousQuestions))
        val path = if (usesSavedStudies) {
            "/api/flashcards/generate-from-studies"
        } else {
            "/api/flashcards/generate"
        }
        return this.cards(
            JSONArray(this.studyHttpClient.request("POST", path, payload, accessToken, expectedStatus = HttpURLConnection.HTTP_OK))
        )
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

            Flashcard(question, answer, wrongOptions, shortAnswer)
        }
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
