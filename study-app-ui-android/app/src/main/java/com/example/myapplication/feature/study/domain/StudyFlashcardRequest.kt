package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.StudyEntry

internal data class PreparedStudyFlashcardRequest(
    val request: FlashcardGenerationRequest,
    val omittedForLimits: Int,
    val withoutDescription: Int
)

internal fun prepareStudyFlashcardRequest(
    subject: String,
    studies: List<StudyEntry>
): PreparedStudyFlashcardRequest {
    val describedStudies = studies
        .filter { it.description.isNotBlank() }
        .sortedByDescending { it.date }
    val selectedStudies = mutableListOf<FlashcardStudyMetadata>()
    var totalDescriptionLength = 0

    for (study in describedStudies) {
        val description = study.description.trim()

        if (selectedStudies.size >= MAX_FLASHCARD_STUDIES) {
            break
        }

        if (totalDescriptionLength + description.length > MAX_FLASHCARD_SOURCE_CHARACTERS) {
            continue
        }

        selectedStudies += FlashcardStudyMetadata(
            date = study.date,
            description = description,
            durationMinutes = study.durationMinutes,
            sessionCount = study.sessionCount
        )
        totalDescriptionLength += description.length
    }

    return PreparedStudyFlashcardRequest(
        request = FlashcardGenerationRequest(
            subject = subject,
            studySummaries = emptyList(),
            studies = selectedStudies
        ),
        omittedForLimits = describedStudies.size - selectedStudies.size,
        withoutDescription = studies.size - describedStudies.size
    )
}

/** Every study of the subject, newest first, for cards built on the device from the user's notes. */
internal fun studyNotesRequest(subject: String, studies: List<StudyEntry>): FlashcardGenerationRequest =
    FlashcardGenerationRequest(
        subject = subject,
        studySummaries = emptyList(),
        studies = studies
            .sortedByDescending { it.date }
            .map { study ->
                FlashcardStudyMetadata(
                    date = study.date,
                    description = study.description.trim(),
                    durationMinutes = study.durationMinutes,
                    sessionCount = study.sessionCount
                )
            }
    )
