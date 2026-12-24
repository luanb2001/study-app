package com.example.myapplication.feature.study.ui

import androidx.compose.runtime.LaunchedEffect
import com.example.myapplication.feature.study.domain.FlashcardMaterialSize
import androidx.compose.runtime.produceState
import com.example.myapplication.feature.study.domain.FlashcardGenerationPlan
import com.example.myapplication.feature.study.domain.FlashcardGenerationQuota
import com.example.myapplication.feature.study.domain.MAX_FLASHCARD_COUNT
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.PrimaryButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.MAX_NOTION_FLASHCARD_PAGES
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.prepareStudyFlashcardRequest
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.ui.theme.spacing
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun StudyMetadataFlashcardGenerationScreen(
    subject: String,
    studies: List<StudyEntry>,
    flashcardGenerator: FlashcardGenerator,
    notionPageSourceProvider: NotionPageSourceProvider?,
    onSave: suspend (List<StoredFlashcard>) -> Boolean,
    onNotionSourceChosen: suspend (String, Map<String, String>) -> Boolean,
    onClose: () -> Unit,
    notionSources: List<SubjectNotionSource> = emptyList()
) {
    val preparedRequest = remember(subject, studies) {
        prepareStudyFlashcardRequest(subject, studies)
    }
    val coroutineScope = rememberCoroutineScope()
    var confirmed by rememberSaveable(subject) { mutableStateOf(false) }
    // The pages linked to the subject come already chosen; new ones are read before being sent.
    val firstLinked = notionSources.firstOrNull()?.connectionId
    var notionConnectionId by rememberSaveable(subject) { mutableStateOf(firstLinked) }
    var notionPageIds by rememberSaveable(subject) {
        mutableStateOf(notionSources.filter { it.connectionId == firstLinked }.map { it.pageId })
    }
    var notionPageTitles by remember(subject) {
        mutableStateOf(notionSources.associate { it.pageId to it.pageTitle })
    }
    var notionPreviewed by remember(subject) { mutableStateOf(false) }
    var plan by rememberSaveable(subject) { mutableStateOf(FlashcardGenerationPlan.UP_TO_10) }
    // Shown next to the choices when the server can tell it; offline the choices still work.
    val quota by produceState<FlashcardGenerationQuota?>(null, flashcardGenerator) {
        value = flashcardGenerator.generationQuota().getOrNull()
    }
    // Linked pages were read when they were linked; only a new page needs its preview first.
    val linkedPageIds = notionSources.filter { it.connectionId == notionConnectionId }.map { it.pageId }.toSet()
    // Pages of the other accounts linked to the subject also count, up to the limit.
    val otherAccountPages = notionSources
        .filter { it.connectionId != notionConnectionId }
        .map { NotionPageLink(it.connectionId, it.pageId) }
        .take((MAX_NOTION_FLASHCARD_PAGES - notionPageIds.size).coerceAtLeast(0))

    // How much the chosen material holds, read on the server without Gemini, once the pages are ready to send.
    val materialRequest = preparedRequest.request.copy(
        notionConnectionId = notionConnectionId.takeIf { notionPageIds.isNotEmpty() },
        notionPageIds = notionPageIds,
        notionPages = otherAccountPages
    )
    val materialReady = (materialRequest.studies.isNotEmpty() || notionPageIds.isNotEmpty() ||
        otherAccountPages.isNotEmpty()) && (notionPageIds.all { it in linkedPageIds } || notionPreviewed)
    val materialSize by produceState<FlashcardMaterialSize?>(null, flashcardGenerator, materialRequest, materialReady) {
        value = null

        if (materialReady) {
            value = flashcardGenerator.flashcardMaterialSize(materialRequest).getOrNull()
        }

    }
    // A choice the material cannot fill falls back to the largest one it can.
    LaunchedEffect(materialSize) {

        if (!plan.fits(materialSize)) {
            plan = FlashcardGenerationPlan.entries.filter { it.maxCards != null && it.fits(materialSize) }
                .maxByOrNull { it.maxCards ?: 0 } ?: FlashcardGenerationPlan.UP_TO_10
        }

    }

    if (confirmed) {
        GeneratedFlashcardsScreen(
            request = preparedRequest.request.copy(
                notionConnectionId = notionConnectionId.takeIf { notionPageIds.isNotEmpty() },
                notionPageIds = notionPageIds,
                notionPages = otherAccountPages,
                cardCount = (plan.maxCards ?: MAX_FLASHCARD_COUNT).coerceAtMost(MAX_FLASHCARD_COUNT),
                plan = plan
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
            .verticalScroll(rememberScrollState()).padding(bottom = LocalFloatingBarClearance.current)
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

                SurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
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
                selection = NotionSelection(notionConnectionId, notionPageIds, notionPreviewed, notionPageTitles),
                onSelectionChange = { selection ->
                    notionConnectionId = selection.connectionId
                    notionPageIds = selection.pageIds
                    notionPreviewed = selection.previewed
                    notionPageTitles = notionPageTitles + selection.pageTitles
                },
                maxPages = MAX_NOTION_FLASHCARD_PAGES - notionSources.count { it.connectionId != notionConnectionId }
            )
        }

        Spacer(Modifier.height(MaterialTheme.spacing.small))
        FlashcardPlanChoice(selected = plan, onSelect = { plan = it }, quota = quota, size = materialSize)
        Spacer(Modifier.height(MaterialTheme.spacing.small))
        Text(
            stringResource(R.string.flashcards_study_generation_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PrimaryButton(
            onClick = {
                confirmed = true
                val connectionId = notionConnectionId

                if (connectionId != null) {
                    coroutineScope.launch {
                        onNotionSourceChosen(connectionId, notionPageIds.associateWith { notionPageTitles[it].orEmpty() })
                    }
                }

            },
            // Linked pages are enough material, even without studies with descriptions.
            enabled = (preparedRequest.request.studies.isNotEmpty() || notionPageIds.isNotEmpty() ||
                otherAccountPages.isNotEmpty()) && (notionPageIds.all { it in linkedPageIds } || notionPreviewed),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.flashcards_study_generation_confirm))
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.cancel))
        }
    }
}
