package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardSubjectSummary
import com.example.myapplication.feature.study.domain.FlashcardSubjects
import com.example.myapplication.feature.study.domain.model.MAX_OPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.WRONG_OPTION_COUNT
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.SurfaceTone
import com.example.myapplication.ui.components.rememberLocalSaveAction
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.theme.spacing
import java.util.UUID

/**
 * Flashcards organized by subject: a line per subject with what is due today, and a shortcut to review it.
 * The cards, generation and Notion pages of each subject are on its own screen.
 */
@Composable
internal fun StoredFlashcardsScreen(
    studyRepository: StudyRepository,
    onBack: () -> Unit,
    onOpenSubject: (String) -> Unit,
    onReviewSubject: (String) -> Unit,
    onGenerateExamples: (String) -> Unit,
    onGenerateFromText: (() -> Unit)? = null
) {
    val cards = studyRepository.flashcards()
    val studies = studyRepository.all()
    val notionSources = studyRepository.subjectNotionSources()
    // A finished review changes the schedules, and with them what is due.
    val reviews = studyRepository.reviewSchedules()
    val subjects by produceState(
        initialValue = FlashcardSubjects.summarize(cards, studies, notionSources) { 0 },
        cards, studies, notionSources, reviews
    ) {
        this.value = FlashcardSubjects.summaries(studyRepository)
    }
    val dueSubjects = subjects.filter { it.dueCount > 0 }
    var creating by rememberSaveable { mutableStateOf<String?>(null) }

    creating?.let { id ->
        FlashcardForm(id, null, creating = true,
            onSave = { studyRepository.saveFlashcard(it, creating = true) }, onDismiss = { creating = null })
    }

    LazyColumn(
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.large),
        contentPadding = PaddingValues(
            top = MaterialTheme.spacing.large,
            bottom = MaterialTheme.spacing.large + LocalFloatingBarClearance.current
        ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        item {
            FlashcardsHeader(
                title = stringResource(R.string.flashcards_title),
                subtitle = stringResource(
                    R.string.flashcards_summary,
                    pluralStringResource(R.plurals.flashcards_card_count, cards.size, cards.size),
                    dueSubjects.sumOf { it.dueCount }.let { due ->
                        if (due == 0) {
                            stringResource(R.string.flashcards_nothing_today)
                        } else {
                            pluralStringResource(R.plurals.flashcards_due_count, due, due)
                        }
                    }
                ),
                onBack = onBack
            )
        }

        if (dueSubjects.isNotEmpty()) {
            item(key = "due") {
                DueTodayCard(dueSubjects, onReviewSubject)
            }
        }

        if (cards.isEmpty()) {
            item(key = "empty") {
                NoCardsCard(
                    subjects = subjects.map { it.subject },
                    onCreate = { creating = UUID.randomUUID().toString() },
                    onGenerateExamples = onGenerateExamples
                )
            }
        }

        if (subjects.isNotEmpty()) {
            item(key = "heading") {
                Text(
                    text = stringResource(R.string.flashcards_subjects_heading),
                    modifier = Modifier
                        .padding(top = MaterialTheme.spacing.medium)
                        .semantics { heading() },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(subjects, key = { "subject-${it.subject.lowercase()}" }) { subject ->
            FlashcardSubjectLine(
                summary = subject,
                onOpen = { onOpenSubject(subject.subject) },
                onReview = { onReviewSubject(subject.subject) }
            )
        }

        if (subjects.isNotEmpty()) {
            item(key = "help") {
                Text(
                    text = stringResource(R.string.flashcards_subjects_help),
                    modifier = Modifier.padding(top = MaterialTheme.spacing.small),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // A pasted text may start a subject that does not exist yet.
        if (onGenerateFromText != null) {
            item(key = "from-text") {
                QuietButton(text = stringResource(R.string.flashcards_generate_from_any_text), onClick = onGenerateFromText)
            }
        }
    }
}

/** The round back button, the title and a line under it, as in the other screens. */
@Composable
internal fun FlashcardsHeader(title: String, subtitle: String, onBack: () -> Unit, overline: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RoundIconButton(
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = stringResource(R.string.back),
            onClick = onBack
        )
        Column(modifier = Modifier.weight(1f)) {

            if (overline != null) {
                Text(overline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Reviews are per subject, so the shortcut starts with the first subject that has cards for today. */
@Composable
private fun DueTodayCard(dueSubjects: List<FlashcardSubjectSummary>, onReviewSubject: (String) -> Unit) {
    val due = dueSubjects.sumOf { it.dueCount }
    val first = dueSubjects.first().subject

    SurfaceCard(modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium), tone = SurfaceTone.TONAL) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
            Text(
                text = stringResource(
                    R.string.flashcards_due_hero,
                    pluralStringResource(R.plurals.flashcards_card_count, due, due),
                    pluralStringResource(R.plurals.flashcards_subject_count, dueSubjects.size, dueSubjects.size)
                ),
                style = MaterialTheme.typography.titleSmall
            )
            PrimaryButton(
                text = stringResource(R.string.flashcards_review_first, first),
                onClick = { onReviewSubject(first) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Without any card yet: create one, or try the examples made on the device from the notes. */
@Composable
private fun NoCardsCard(subjects: List<String>, onCreate: () -> Unit, onGenerateExamples: (String) -> Unit) {
    var menuExpanded by rememberSaveable { mutableStateOf(false) }

    SurfaceCard(modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium)) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            Text(
                stringResource(if (subjects.isEmpty()) R.string.flashcards_no_subjects else R.string.flashcards_no_cards_yet),
                style = MaterialTheme.typography.bodyMedium
            )
            SecondaryButton(text = stringResource(R.string.flashcard_new), onClick = onCreate)

            if (subjects.isEmpty()) {
                Text(
                    stringResource(R.string.flashcards_examples_no_studies),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column {
                    SecondaryButton(text = stringResource(R.string.flashcards_generate_examples), onClick = { menuExpanded = true })
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {

                        subjects.forEach { subject ->
                            DropdownMenuItem(
                                text = { Text(subject) },
                                onClick = {
                                    menuExpanded = false
                                    onGenerateExamples(subject)
                                }
                            )
                        }

                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardSubjectLine(summary: FlashcardSubjectSummary, onOpen: () -> Unit, onReview: () -> Unit) {
    val reviewDescription = pluralStringResource(
        R.plurals.flashcards_review_count_accessibility, summary.dueCount, summary.dueCount, summary.subject
    )
    val cardsLine = stringResource(
        R.string.flashcards_summary,
        pluralStringResource(R.plurals.flashcards_card_count, summary.cardCount, summary.cardCount),
        if (summary.dueCount == 0) {
            stringResource(R.string.flashcards_nothing_today)
        } else {
            pluralStringResource(R.plurals.flashcards_due_count, summary.dueCount, summary.dueCount)
        }
    )
    val notionLine = if (summary.notionPageCount == 0) {
        stringResource(R.string.flashcards_notion_none)
    } else {
        pluralStringResource(R.plurals.flashcards_notion_page_count, summary.notionPageCount, summary.notionPageCount)
    }

    SurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .clickable(role = Role.Button, onClick = onOpen)
                    .padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(summary.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(cardsLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(notionLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

            if (summary.dueCount > 0) {
                PrimaryButton(
                    onClick = onReview,
                    modifier = Modifier
                        .padding(end = MaterialTheme.spacing.medium)
                        .semantics { contentDescription = reviewDescription },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(stringResource(R.string.flashcards_review_count, summary.dueCount))
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.padding(end = MaterialTheme.spacing.large).size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** The wrong choices of a card, in one line under its answer. */
@Composable
internal fun WrongOptionsSummary(wrongOptions: List<String>) {

    if (wrongOptions.isEmpty()) return

    Text(
        text = stringResource(R.string.flashcard_wrong_options_summary, wrongOptions.joinToString(" · ")),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun FlashcardForm(
    id: String,
    original: StoredFlashcard?,
    creating: Boolean,
    onSave: suspend (StoredFlashcard) -> Boolean,
    onDismiss: () -> Unit,
    editSubject: Boolean = true
) {
    var subject by rememberSaveable(id) { mutableStateOf(original?.subject.orEmpty()) }
    var question by rememberSaveable(id) { mutableStateOf(original?.question.orEmpty()) }
    var answer by rememberSaveable(id) { mutableStateOf(original?.answer.orEmpty()) }
    var wrongOptions by rememberSaveable(id) {
        mutableStateOf<List<String>>(
            ArrayList(original?.wrongOptions?.takeIf { it.size == WRONG_OPTION_COUNT } ?: List(WRONG_OPTION_COUNT) { "" })
        )
    }
    var shortAnswer by rememberSaveable(id) { mutableStateOf(original?.shortAnswer.orEmpty()) }
    // All three blank means a card without its own choices; one or two filled is not valid.
    val chosenOptions = wrongOptions.map { it.trim() }.takeUnless { options -> options.all { it.isEmpty() } }.orEmpty()
    val isLongAnswer = answer.trim().length > MAX_OPTION_LENGTH
    // Only an answer too long to be a choice keeps a short version.
    val card = StoredFlashcard(
        subject.trim(), question.trim(), answer.trim(), id, chosenOptions,
        shortAnswer.trim().takeIf { isLongAnswer && it.isNotEmpty() }
    )
    val action = rememberLocalSaveAction(save = { onSave(card) }, onSaved = onDismiss)

    AlertDialog(
        onDismissRequest = { if (!action.saving) onDismiss() },
        title = { Text(stringResource(if (creating) R.string.flashcard_new else R.string.flashcard_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {

                if (editSubject) {
                    StudyTextField(subject, { subject = it }, enabled = !action.saving,
                        label = stringResource(R.string.sync_field_subject))
                }

                StudyTextField(question, { question = it }, enabled = !action.saving,
                    label = stringResource(R.string.flashcard_question_label))
                StudyTextField(answer, { answer = it }, enabled = !action.saving,
                    label = stringResource(R.string.flashcard_answer_label))

                if (isLongAnswer) {
                    StudyTextField(
                        shortAnswer, { shortAnswer = it }, enabled = !action.saving,
                        label = stringResource(R.string.flashcard_short_answer_label),
                        supportingText = stringResource(R.string.flashcard_short_answer_help),
                        isError = shortAnswer.trim().length > MAX_OPTION_LENGTH
                    )
                }
                Text(
                    text = stringResource(R.string.flashcard_wrong_options_help),
                    modifier = Modifier.padding(vertical = MaterialTheme.spacing.small),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                wrongOptions.forEachIndexed { index, option ->
                    StudyTextField(option, { text -> wrongOptions = ArrayList(wrongOptions).apply { this[index] = text } },
                        enabled = !action.saving,
                        label = stringResource(R.string.flashcard_wrong_option_label, index + 1))
                }

                LocalSaveFeedback(action, R.string.study_change_save_error)
            }
        },
        confirmButton = {
            TextButton(onClick = action::submit, enabled = !action.saving && card.isValid()) {
                Text(stringResource(R.string.flashcard_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !action.saving) { Text(stringResource(R.string.cancel)) }
        }
    )
}
