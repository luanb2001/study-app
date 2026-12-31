package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardSourceCheck
import com.example.myapplication.feature.study.domain.FlashcardSourceState
import com.example.myapplication.feature.study.domain.FlashcardSubjects
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.ui.components.BackTitleHeader
import com.example.myapplication.ui.components.ConfirmActionDialog
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.SurfaceTone
import com.example.myapplication.ui.design.DueTag
import com.example.myapplication.ui.design.DueTagKind
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.theme.spacing
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
internal fun FlashcardSubjectScreen(
    subject: String,
    studyRepository: StudyRepository,
    notionPageSourceProvider: NotionPageSourceProvider?,
    onBack: () -> Unit,
    flashcardGenerator: FlashcardGenerator? = null,
    onReview: () -> Unit,
    onGenerateFromStudies: (() -> Unit)?,
    onGenerateFromText: (() -> Unit)?,
    onGenerateExamples: () -> Unit
) {
    val subjectKey = studySubjectKey(subject)
    val cards = studyRepository.flashcards().filter { studySubjectKey(it.subject) == subjectKey }
    val sources = studyRepository.subjectNotionSources().filter { studySubjectKey(it.subject) == subjectKey }
    val reviews = studyRepository.reviewSchedules()
    val dueIds by produceState(emptySet<String>(), cards, reviews) {
        this.value = FlashcardSubjects.dueCards(studyRepository.flashcardReviewState(subject)).map { it.id }.toSet()
    }
    var linking by rememberSaveable { mutableStateOf(false) }
    // Frozen when the button is tapped, so nothing recomposed later can call Gemini again.
    var refreshTarget by remember { mutableStateOf<List<Pair<NotionPageLink, List<StoredFlashcard>>>?>(null) }
    var refreshMessage by rememberSaveable { mutableStateOf<String?>(null) }
    // Only generated cards with a source are checked, and only against pages linked to the subject. Offline the
    // check fails quietly and nothing is marked.
    val sourceStates by produceState(emptyMap<String, FlashcardSourceState>(), cards, sources, notionPageSourceProvider) {
        val pages = FlashcardSourceCheck.pagesToCheck(cards, sources)

        if (notionPageSourceProvider == null || pages.isEmpty()) {
            this.value = emptyMap()
            return@produceState
        }

        notionPageSourceProvider.notionPageStatus(pages).onSuccess { statuses ->
            this.value = FlashcardSourceCheck.states(cards, sources, statuses)
        }
    }
    val refreshBatches = FlashcardSourceCheck.refreshBatches(cards, sources, sourceStates)
    val outdatedCount = refreshBatches.sumOf { it.second.size }

    val target = refreshTarget

    if (target != null && flashcardGenerator != null) {
        FlashcardRefreshScreen(
            subject = subject,
            batches = target,
            pageTitles = sources.associate { it.pageId to it.pageTitle },
            flashcardGenerator = flashcardGenerator,
            onApply = studyRepository::applyFlashcardRefresh,
            onFailure = { message ->
                refreshMessage = message
                refreshTarget = null
            },
            onClose = { refreshTarget = null }
        )
        return
    }

    // Account names, and which links lost their account; unknown while offline.
    val connections by produceState<List<NotionConnection>?>(null, notionPageSourceProvider, linking) {
        this.value = notionPageSourceProvider?.notionConnections()?.getOrNull()
    }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var openCard by rememberSaveable { mutableStateOf<String?>(null) }
    var generateOpen by rememberSaveable { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val generateState = stringResource(if (generateOpen) R.string.expanded_state else R.string.collapsed_state)

    editing?.let { id ->
        FlashcardForm(
            id, cards.firstOrNull { it.id == id } ?: StoredFlashcard(subject.trim(), "", "", id), creating,
            onSave = { studyRepository.saveFlashcard(it, creating) }, onDismiss = { editing = null },
            editSubject = false
        )
    }

    deleting?.let { id ->
        ConfirmActionDialog(R.string.flashcard_delete, R.string.flashcard_delete_confirmation, R.string.delete,
            onConfirm = { studyRepository.deleteFlashcard(id) }, onDismiss = { deleting = null })
    }

    if (linking && notionPageSourceProvider != null) {
        NotionLinkDialog(
            subject = subject,
            sources = sources,
            notionPageSourceProvider = notionPageSourceProvider,
            onSave = { connectionId, pages -> studyRepository.replaceNotionPages(subject, connectionId, pages) },
            onDismiss = { linking = false }
        )
    }

    LazyColumn(
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.large),
        contentPadding = PaddingValues(
            top = MaterialTheme.spacing.large,
            bottom = MaterialTheme.spacing.large + LocalFloatingBarClearance.current
        ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
    ) {
        item {
            BackTitleHeader(
                title = subject,
                subtitle = pluralStringResource(R.plurals.flashcards_card_count, cards.size, cards.size),
                onBack = onBack,
                overline = stringResource(R.string.flashcards_title)
            )
        }

        if (outdatedCount > 0 || refreshMessage != null) {
            item(key = "refresh") {
                RefreshNotice(
                    outdatedCount = outdatedCount,
                    pageTitles = refreshBatches.map { (page, _) ->
                        sources.firstOrNull { it.pageId == page.pageId }?.pageTitle.orEmpty()
                    }.filter { it.isNotBlank() }.distinct(),
                    message = refreshMessage,
                    canRefresh = flashcardGenerator != null,
                    onRefresh = {
                        refreshMessage = null
                        refreshTarget = refreshBatches
                    }
                )
            }
        }

        item(key = "review") {
            SurfaceCard(modifier = Modifier.fillMaxWidth(), tone = SurfaceTone.TONAL) {
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                    Text(
                        text = when {
                            dueIds.isNotEmpty() -> pluralStringResource(R.plurals.flashcards_subject_due, dueIds.size, dueIds.size)
                            cards.isEmpty() -> stringResource(R.string.flashcards_subject_empty)
                            else -> stringResource(R.string.flashcards_subject_nothing_due)
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    PrimaryButton(
                        text = stringResource(R.string.flashcards_review_now),
                        onClick = onReview,
                        modifier = Modifier.fillMaxWidth(),
                        // Without cards, the review needs to generate questions from the studies.
                        enabled = cards.isNotEmpty() || onGenerateFromStudies != null
                    )
                }
            }
        }

        item(key = "actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                SecondaryButton(
                    text = stringResource(R.string.flashcard_new_short),
                    onClick = {
                        creating = true
                        editing = UUID.randomUUID().toString()
                    },
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Add
                )

                SecondaryButton(
                    text = stringResource(R.string.flashcards_generate),
                    onClick = { generateOpen = !generateOpen },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { stateDescription = generateState },
                    icon = Icons.Outlined.AutoAwesome
                )
            }
        }

        if (generateOpen) {
            item(key = "generate") {
                GenerateChoices(onGenerateFromStudies, onGenerateFromText, onGenerateExamples)
            }
        }

        item(key = "notion") {
            NotionSourcesCard(
                sources = sources,
                connections = connections,
                canLink = notionPageSourceProvider != null,
                onLink = { linking = true },
                onUnlink = { source -> coroutineScope.launch { studyRepository.unlinkNotionPage(source.id) } }
            )
        }

        item(key = "cards-heading") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.flashcards_cards_heading),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    pluralStringResource(R.plurals.flashcards_card_count, cards.size, cards.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (cards.isNotEmpty()) {
            item(key = "cards") {
                SurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {

                    cards.forEachIndexed { index, card ->

                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        FlashcardLine(
                            card = card,
                            due = card.id in dueIds,
                            sourceState = sourceStates[card.id],
                            open = openCard == card.id,
                            onToggle = { openCard = if (openCard == card.id) null else card.id },
                            onEdit = {
                                creating = false
                                editing = card.id
                            },
                            onDelete = { deleting = card.id }
                        )
                    }

                }
            }
        }

    }
}

@Composable
private fun FlashcardLine(
    card: StoredFlashcard,
    due: Boolean,
    sourceState: FlashcardSourceState?,
    open: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val openState = stringResource(if (open) R.string.expanded_state else R.string.collapsed_state)

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = openState }
                .padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
        ) {
            Text(
                card.question,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {

                if (due) DueTag(stringResource(R.string.flashcards_card_due_tag), DueTagKind.TODAY)

                when (sourceState) {
                    FlashcardSourceState.PAGE_CHANGED ->
                        DueTag(stringResource(R.string.flashcards_source_changed_tag), DueTagKind.ATTENTION)
                    FlashcardSourceState.NO_ACCESS ->
                        DueTag(stringResource(R.string.flashcards_source_no_access_tag), DueTagKind.NEUTRAL)
                    else -> Unit
                }

            }

        }

        if (open) {
            Column(
                modifier = Modifier.padding(
                    start = MaterialTheme.spacing.large, end = MaterialTheme.spacing.large,
                    bottom = MaterialTheme.spacing.medium
                ),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
            ) {
                Text(card.answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                WrongOptionsSummary(card.wrongOptions)
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                    SecondaryButton(text = stringResource(R.string.flashcard_edit), onClick = onEdit)
                    QuietButton(
                        text = stringResource(R.string.delete), onClick = onDelete,
                        contentColor = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

    }
}
