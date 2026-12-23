package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.layout.PaddingValues
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.SecondaryButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.MAX_OPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.WRONG_OPTION_COUNT
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.ui.components.ConfirmActionDialog
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.rememberLocalSaveAction
import com.example.myapplication.ui.theme.spacing
import java.util.Locale
import java.util.UUID

@Composable
internal fun StoredFlashcardsScreen(
    studyRepository: StudyRepository,
    onBack: () -> Unit,
    onReviewSubject: (String) -> Unit,
    onGenerateExamples: (String) -> Unit,
    onGenerate: (() -> Unit)? = null,
    onGenerateFromStudies: ((String) -> Unit)? = null
) {
    val cards = studyRepository.flashcards()
    val cardsBySubject = cards.groupBy { studySubjectKey(it.subject) }
    val exampleSubjects = studyRepository.all()
        .sortedByDescending { it.date }
        .map { it.subject.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase(Locale.ROOT) }
        .sortedBy { it.lowercase(Locale.ROOT) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var exampleSubjectMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var studyMetadataMenuExpanded by rememberSaveable { mutableStateOf(false) }

    editing?.let { id ->
        FlashcardForm(id, cards.firstOrNull { it.id == id }, creating,
            onSave = { studyRepository.saveFlashcard(it, creating) }, onDismiss = { editing = null })
    }

    deleting?.let { id ->
        ConfirmActionDialog(R.string.flashcard_delete, R.string.flashcard_delete_confirmation, R.string.delete,
            onConfirm = { studyRepository.deleteFlashcard(id) }, onDismiss = { deleting = null })
    }

    LazyColumn(
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.large),
        contentPadding = PaddingValues(top = MaterialTheme.spacing.large, bottom = MaterialTheme.spacing.large + LocalFloatingBarClearance.current)
    ) {
        item {
            TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            Text(stringResource(R.string.flashcards_title), style = MaterialTheme.typography.headlineMedium)
            PrimaryButton(onClick = {
                creating = true
                editing = UUID.randomUUID().toString()
            }) {
                Text(stringResource(R.string.flashcard_new))
            }

            if (onGenerate != null) {
                SecondaryButton(onClick = onGenerate) {
                    Text(stringResource(R.string.flashcards_generate_title))
                }
            } else {
                Text(stringResource(R.string.flashcards_generate_sign_in))
            }

            if (onGenerateFromStudies != null) {
                SecondaryButton(
                    onClick = { studyMetadataMenuExpanded = true },
                    enabled = exampleSubjects.isNotEmpty()
                ) {
                    Text(stringResource(R.string.flashcards_study_generation_action))
                }
                DropdownMenu(
                    expanded = studyMetadataMenuExpanded,
                    onDismissRequest = { studyMetadataMenuExpanded = false }
                ) {

                    exampleSubjects.forEach { subject ->
                        DropdownMenuItem(
                            text = { Text(subject) },
                            onClick = {
                                studyMetadataMenuExpanded = false
                                onGenerateFromStudies(subject)
                            }
                        )
                    }

                }
            }

            SecondaryButton(
                onClick = { exampleSubjectMenuExpanded = true },
                enabled = exampleSubjects.isNotEmpty()
            ) {
                Text(stringResource(R.string.flashcards_generate_examples))
            }
            DropdownMenu(
                expanded = exampleSubjectMenuExpanded,
                onDismissRequest = { exampleSubjectMenuExpanded = false }
            ) {

                exampleSubjects.forEach { subject ->
                    DropdownMenuItem(
                        text = { Text(subject) },
                        onClick = {
                            exampleSubjectMenuExpanded = false
                            onGenerateExamples(subject)
                        }
                    )
                }

            }

            if (exampleSubjects.isEmpty()) {
                Text(stringResource(R.string.flashcards_examples_no_studies))
            }
        }

        cardsBySubject.forEach { (subjectKey, subjectCards) ->
            val subject = subjectCards.first().subject

            item(key = "subject-$subjectKey") {
                SubjectReviewHeader(subject, onReview = { onReviewSubject(subject) })
            }

            items(subjectCards, key = { it.id }) { card ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.small)) {
                    Text(card.question, style = MaterialTheme.typography.titleMedium)
                    Text(card.answer)
                    WrongOptionsSummary(card.wrongOptions)
                    Row {
                        TextButton(onClick = {
                            creating = false
                            editing = card.id
                        }) {
                            Text(stringResource(R.string.flashcard_edit))
                        }
                        TextButton(onClick = { deleting = card.id }) { Text(stringResource(R.string.delete)) }
                    }
                }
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
private fun SubjectReviewHeader(subject: String, onReview: () -> Unit) {
    val reviewDescription = stringResource(R.string.flashcards_review_subject_accessibility, subject)
    Column(modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.large)) {
        Text(
            text = subject,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        PrimaryButton(
            onClick = onReview,
            modifier = Modifier.semantics { contentDescription = reviewDescription }
        ) {
            Text(stringResource(R.string.flashcards_review_subject))
        }
    }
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
