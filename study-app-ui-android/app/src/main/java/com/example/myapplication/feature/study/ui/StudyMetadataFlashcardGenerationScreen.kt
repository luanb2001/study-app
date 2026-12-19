package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardStudyMetadata
import com.example.myapplication.feature.study.domain.MAX_FLASHCARD_SOURCE_CHARACTERS
import com.example.myapplication.feature.study.domain.MAX_FLASHCARD_STUDIES
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.ui.theme.spacing
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun StudyMetadataFlashcardGenerationScreen(
    subject: String,
    studies: List<StudyEntry>,
    flashcardGenerator: FlashcardGenerator,
    notionPageSourceProvider: NotionPageSourceProvider?,
    onSave: suspend (List<StoredFlashcard>) -> Boolean,
    onClose: () -> Unit
) {
    val preparedRequest = remember(subject, studies) {
        prepareStudyFlashcardRequest(subject, studies)
    }
    var confirmed by rememberSaveable(subject) { mutableStateOf(false) }
    var notionConnectionId by rememberSaveable(subject) { mutableStateOf<String?>(null) }
    var notionPageIds by rememberSaveable(subject) { mutableStateOf(emptyList<String>()) }
    var notionPreviewed by remember(subject) { mutableStateOf(false) }

    if (confirmed) {
        GeneratedFlashcardsScreen(
            request = preparedRequest.request.copy(
                notionConnectionId = notionConnectionId.takeIf { notionPageIds.isNotEmpty() },
                notionPageIds = notionPageIds
            ),
            flashcardGenerator = flashcardGenerator,
            onSave = onSave,
            onClose = onClose,
            restartOnRecreation = false
        )

        return
    }

    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        Text(
            text = stringResource(R.string.flashcards_study_generation_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(subject, style = MaterialTheme.typography.titleLarge)

        if (preparedRequest.request.studies.isEmpty()) {
            Text(
                text = stringResource(R.string.flashcards_study_generation_no_descriptions),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                stringResource(
                    R.string.flashcards_study_generation_count,
                    preparedRequest.request.studies.size
                )
            )

            if (preparedRequest.omittedForLimits > 0) {
                Text(
                    stringResource(
                        R.string.flashcards_study_generation_limit,
                        preparedRequest.request.studies.size,
                        preparedRequest.omittedForLimits
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (preparedRequest.withoutDescription > 0) {
                Text(
                    stringResource(
                        R.string.flashcards_study_generation_without_description,
                        preparedRequest.withoutDescription
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(MaterialTheme.spacing.small))
            Text(
                stringResource(R.string.flashcards_study_generation_preview),
                style = MaterialTheme.typography.titleMedium
            )
            preparedRequest.request.studies.forEach { study ->

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(MaterialTheme.spacing.medium),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)
                    ) {
                        Text(
                            stringResource(
                                R.string.flashcards_study_generation_metadata,
                                study.date.format(dateFormatter),
                                study.durationMinutes,
                                study.sessionCount
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(study.description)
                    }
                }

            }
        }

        if (notionPageSourceProvider != null) {
            Spacer(Modifier.height(MaterialTheme.spacing.small))
            NotionSourceSection(
                subject = subject,
                notionPageSourceProvider = notionPageSourceProvider,
                selection = NotionSelection(notionConnectionId, notionPageIds, notionPreviewed),
                onSelectionChange = { selection ->
                    notionConnectionId = selection.connectionId
                    notionPageIds = selection.pageIds
                    notionPreviewed = selection.previewed
                }
            )
        }

        Spacer(Modifier.height(MaterialTheme.spacing.small))
        Text(
            stringResource(R.string.flashcards_study_generation_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = { confirmed = true },
            enabled = preparedRequest.request.studies.isNotEmpty() &&
                (notionPageIds.isEmpty() || notionPreviewed),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.flashcards_study_generation_confirm))
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.cancel))
        }
    }
}

private data class PreparedStudyFlashcardRequest(
    val request: FlashcardGenerationRequest,
    val omittedForLimits: Int,
    val withoutDescription: Int
)

private fun prepareStudyFlashcardRequest(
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
