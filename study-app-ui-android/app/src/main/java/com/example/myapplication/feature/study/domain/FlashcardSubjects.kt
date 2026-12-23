package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import java.util.Locale

/** One line of the Flashcards screen. [dueCount] is what the next review of the subject starts with. */
internal data class FlashcardSubjectSummary(
    val subject: String,
    val cardCount: Int,
    val dueCount: Int,
    val notionPageCount: Int
)

internal object FlashcardSubjects {
    /**
     * Subjects with cards, studies or linked pages, in alphabetical order. The name comes from the cards first,
     * then from the most recent study, since the same subject may be typed in different ways.
     */
    fun summarize(
        cards: List<StoredFlashcard>,
        studies: List<StudyEntry>,
        notionSources: List<SubjectNotionSource>,
        dueCount: (String) -> Int
    ): List<FlashcardSubjectSummary> {
        val names = linkedMapOf<String, String>()
        val named = cards.map { it.subject } + studies.sortedByDescending { it.date }.map { it.subject } +
            notionSources.map { it.subject }

        for (subject in named) {

            if (subject.isBlank()) continue

            names.putIfAbsent(studySubjectKey(subject), subject.trim())
        }

        return names
            .map { (key, subject) ->
                FlashcardSubjectSummary(
                    subject = subject,
                    cardCount = cards.count { studySubjectKey(it.subject) == key },
                    dueCount = dueCount(key),
                    notionPageCount = notionSources.count { studySubjectKey(it.subject) == key }
                )
            }
            .sortedBy { it.subject.lowercase(Locale.ROOT) }
    }

    /** Uses the same selection as the review, so the numbers match what it shows. */
    suspend fun summaries(studyRepository: StudyRepository): List<FlashcardSubjectSummary> {
        val cards = studyRepository.flashcards()
        val due = cards
            .map { studySubjectKey(it.subject) to it.subject }
            .distinctBy { it.first }
            .associate { (key, subject) -> key to this.dueCards(studyRepository.flashcardReviewState(subject)).size }

        return this.summarize(cards, studyRepository.all(), studyRepository.subjectNotionSources()) { due[it] ?: 0 }
    }

    /** The saved cards the next review of the subject starts with. */
    fun dueCards(state: FlashcardReviewState): List<StoredFlashcard> = FlashcardReviewPlanner.select(state)
}
