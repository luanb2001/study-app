package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource

/** The fewest questions worth a study, the same as the shortest review. */
const val MIN_STUDY_FLASHCARDS = 5

/** Whether a subject can be studied with flashcards, and why not when it cannot. */
sealed interface FlashcardStudyAvailability {
    /** The subject has enough saved cards, so it also works offline and signed out. */
    data object SavedCards : FlashcardStudyAvailability

    /** The studies and linked pages hold about this many questions. */
    data class Material(val estimatedCards: Int) : FlashcardStudyAvailability

    data object SignedOut : FlashcardStudyAvailability

    data object NoMaterial : FlashcardStudyAvailability

    data object TooLittle : FlashcardStudyAvailability

    data object Checking : FlashcardStudyAvailability

    data class CheckFailed(val failure: Throwable?) : FlashcardStudyAvailability

    val isAvailable: Boolean get() = this is SavedCards || this is Material
}

object FlashcardStudyCheck {
    /**
     * What is known without asking the server, or null when the material must be measured there. [canGenerate]
     * is false when signed out.
     */
    fun local(
        savedCards: Int, studies: List<StudyEntry>, sources: List<SubjectNotionSource>, canGenerate: Boolean
    ): FlashcardStudyAvailability? = when {
        savedCards >= MIN_STUDY_FLASHCARDS -> FlashcardStudyAvailability.SavedCards
        !canGenerate -> FlashcardStudyAvailability.SignedOut
        sources.isEmpty() && studies.none { it.description.isNotBlank() } -> FlashcardStudyAvailability.NoMaterial
        else -> null
    }

    /** Measures the studies and linked pages on the server, without using Gemini. */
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
