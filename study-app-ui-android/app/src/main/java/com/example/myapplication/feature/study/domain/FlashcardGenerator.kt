package com.example.myapplication.feature.study.domain

data class FlashcardGenerationRequest(
    val subject: String,
    val studySummaries: List<String>
)

data class Flashcard(
    val question: String,
    val answer: String
)

interface FlashcardGenerator {
    suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>>
}

internal enum class FlashcardGenerationError {
    CONNECTION, QUOTA, SESSION, REMOTE
}

internal class FlashcardGenerationFailure(
    val reason: FlashcardGenerationError,
    val retryAtMillis: Long = 0
) : Exception()
