package com.example.myapplication.feature.study.data.mock

import android.content.res.Resources
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.StudyNotesProgress
import com.example.myapplication.feature.study.domain.StudyNotesTexts
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The texts of the cards made on the device, from the app resources. */
internal class ResourceStudyNotesTexts(private val resources: Resources) : StudyNotesTexts {
    override val locale: Locale = Locale.forLanguageTag(resources.getString(R.string.app_language_tag))

    private val dayFormatter =
        DateTimeFormatter.ofPattern(resources.getString(R.string.date_format_numeric), this.locale)

    override fun meaning(term: String): String = this.resources.getString(R.string.notes_card_meaning, term)

    override fun purpose(term: String): String = this.resources.getString(R.string.notes_card_purpose, term)

    override fun pluralDefinition(term: String): String =
        this.resources.getString(R.string.notes_card_plural_definition, term)

    override fun definition(term: String): String = this.resources.getString(R.string.notes_card_definition, term)

    override fun gap(sentence: String): String = this.resources.getString(R.string.notes_card_gap, sentence)

    override fun studiedOn(subject: String, date: LocalDate): String =
        this.resources.getString(R.string.notes_card_studied_on, subject, date.format(this.dayFormatter))

    override fun progressQuestion(subject: String): String =
        this.resources.getString(R.string.notes_card_progress, subject)

    override fun progressAnswer(progress: StudyNotesProgress): String = this.resources.getString(
        R.string.notes_card_progress_answer,
        this.resources.getQuantityString(R.plurals.notes_card_studies, progress.studies, progress.studies),
        this.resources.getQuantityString(R.plurals.notes_card_sessions, progress.sessions, progress.sessions),
        this.time(progress.minutes),
        this.period(progress)
    )

    override fun reflections(subject: String): List<String> = listOf(
        this.resources.getString(R.string.notes_card_main_idea, subject),
        this.resources.getString(R.string.notes_card_explain, subject),
        this.resources.getString(R.string.notes_card_doubt, subject)
    )

    override fun withoutNotes(subject: String): String =
        this.resources.getString(R.string.notes_card_without_notes, subject)

    private fun time(minutes: Int): String {
        val hours = minutes / MINUTES_PER_HOUR

        return if (hours == 0) {
            this.resources.getString(R.string.study_time_minutes, minutes)
        } else {
            this.resources.getString(R.string.study_time_hours_minutes, hours, minutes % MINUTES_PER_HOUR)
        }
    }

    private fun period(progress: StudyNotesProgress): String {
        val first = progress.firstDay.format(this.dayFormatter)
        val last = progress.lastDay.format(this.dayFormatter)

        return if (first == last) {
            this.resources.getString(R.string.notes_card_on_day, first)
        } else {
            this.resources.getString(R.string.notes_card_between_days, first, last)
        }
    }

    private companion object {
        const val MINUTES_PER_HOUR = 60
    }
}
