package com.example.myapplication.feature.study.data.mock

import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.model.MAX_DESCRIPTION_LENGTH

object MockFlashcardGenerator : FlashcardGenerator {
    override suspend fun generate(
        request: FlashcardGenerationRequest
    ): Result<List<Flashcard>> {
        val context = request.studySummaries
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(separator = "\n\n")
            .take(MAX_DESCRIPTION_LENGTH)
            .ifBlank { "Use suas anotações sobre ${request.subject} para responder." }

        return Result.success(
            listOf(
                Flashcard(
                    question = "Qual foi a ideia principal estudada em ${request.subject}?",
                    answer = context
                ),
                Flashcard(
                    question = "Como você resumiria o que aprendeu sobre ${request.subject}?",
                    answer = context
                ),
                Flashcard(
                    question = "Que pontos importantes você deve lembrar sobre ${request.subject}?",
                    answer = context
                )
            )
        )
    }
}
