package com.example.myapplication.feature.study.data.remote

import com.example.myapplication.core.data.remote.StudyHttpClient
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import java.net.HttpURLConnection
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal class FlashcardApiClient(private val studyHttpClient: StudyHttpClient = StudyHttpClient()) {
    fun generateFlashcards(accessToken: String, request: FlashcardGenerationRequest): List<Flashcard> {
        val payload = JSONObject().put("subject", request.subject)
            .put("studySummaries", JSONArray(request.studySummaries))
        val response = JSONArray(
            this.studyHttpClient.request(
                "POST", "/api/flashcards/generate", payload, accessToken,
                expectedStatus = HttpURLConnection.HTTP_OK,
                readTimeoutMillis = GENERATION_TIMEOUT_MILLIS
            )
        )

        if (response.length() > 3) throw JSONException("Too many flashcards.")

        return (0 until response.length()).map { index ->
            val card = response.getJSONObject(index)
            val question = card.get("question") as? String
            val answer = card.get("answer") as? String

            if (question.isNullOrBlank() || question.length > 500 || '\u0000' in question ||
                answer.isNullOrBlank() || answer.length > 2_000 || '\u0000' in answer
            ) {
                throw JSONException("Invalid flashcard.")
            }

            Flashcard(question, answer)
        }
    }

    private companion object {
        const val GENERATION_TIMEOUT_MILLIS = 30_000
    }
}
