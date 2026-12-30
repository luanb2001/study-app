package com.example.myapplication.feature.study.data.mock

import android.content.Context
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.StudyNotesFlashcards

/** Offline cards built from the user's own study notes, used without an account. */
class MockFlashcardGenerator(private val context: Context) : FlashcardGenerator {
    override suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>> =
        Result.success(StudyNotesFlashcards.build(request, ResourceStudyNotesTexts(this.context.resources)))
}
