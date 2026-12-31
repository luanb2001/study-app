package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource

const val MIN_STUDY_FLASHCARDS = 5

sealed interface FlashcardStudyAvailability {
    data object SavedCards : FlashcardStudyAvailability

    data class Material(val estimatedCards: Int) : FlashcardStudyAvailability

    data object SignedOut : FlashcardStudyAvailability

    data object NoMaterial : FlashcardStudyAvailability

    data object TooLittle : FlashcardStudyAvailability

    data object Checking : FlashcardStudyAvailability

    data class CheckFailed(val failure: Throwable?) : FlashcardStudyAvailability

    val isAvailable: Boolean get() = this is SavedCards || this is Material
}

object FlashcardStudyCheck {
    /** Returns null when only the server can tell, by measuring the material. */
    fun local(
        savedCards: Int, studies: List<StudyEntry>, sources: List<SubjectNotionSource>, canGenerate: Boolean
    ): FlashcardStudyAvailability? = when {
        savedCards >= MIN_STUDY_FLASHCARDS -> FlashcardStudyAvailability.SavedCards
        !canGenerate -> FlashcardStudyAvailability.SignedOut
        sources.isEmpty() && studies.none { it.description.isNotBlank() } -> FlashcardStudyAvailability.NoMaterial
        else -> null
    }

    suspend fun measure(
        subject: String, studies: List<StudyEntry>, sources: List<SubjectNotionSource>,
        flashcardGenerator: FlashcardGenerator
    ): FlashcardStudyAvailability {
        val request = prepareStudyFlashcardRequest(subject, studies).request.copy(
            notionPages = sources.map { NotionPageLink(it.connectionId, it.pageId) }.take(MAX_NOTION_FLASHCARD_PAGES)
        )
        var result = flashcardGenerator.flashcardMaterialSize(request)
        val reason = (result.exceptionOrNull() as? FlashcardGenerationFailure)?.reason

        // As in the review, the studies alone still count when the Notion connection is gone.
        if (request.studies.isNotEmpty() && request.notionPages.isNotEmpty() &&
            (reason == FlashcardGenerationError.NOTION_MISSING || reason == FlashcardGenerationError.NOTION_RECONNECT)
        ) {
            result = flashcardGenerator.flashcardMaterialSize(request.copy(notionPages = emptyList()))
        }

        val size = result.getOrElse { return FlashcardStudyAvailability.CheckFailed(it) }

        return if (size.estimatedCards >= MIN_STUDY_FLASHCARDS) {
            FlashcardStudyAvailability.Material(size.estimatedCards)
        } else {
            FlashcardStudyAvailability.TooLittle
        }
    }
}
