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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.ui.components.BackTitleHeader
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardSourceCheck
import com.example.myapplication.feature.study.domain.FlashcardSourceState
import com.example.myapplication.feature.study.domain.FlashcardSubjects
import com.example.myapplication.feature.study.domain.MAX_NOTION_FLASHCARD_PAGES
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.ui.components.ConfirmActionDialog
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.SurfaceTone
import com.example.myapplication.ui.design.DueTag
import com.example.myapplication.ui.design.DueTagKind
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.theme.spacing
import java.util.UUID
import kotlinx.coroutines.launch

/**
 * One subject: review it, create or generate cards, choose its Notion pages and see its cards. A card opens to
 * show the answer, with Edit and Delete.
 */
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

/** Cards from a page edited since they were made; refreshing them always asks for confirmation first. */
@Composable
private fun RefreshNotice(
    outdatedCount: Int,
    pageTitles: List<String>,
    message: String?,
    canRefresh: Boolean,
    onRefresh: () -> Unit
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth(), tone = SurfaceTone.ATTENTION) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {

            if (outdatedCount > 0) {
                Text(
                    pluralStringResource(R.plurals.flashcards_refresh_notice, outdatedCount, outdatedCount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(
                        R.string.flashcards_refresh_notice_help,
                        pageTitles.joinToString().ifBlank { stringResource(R.string.flashcards_notion_untitled) }
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (message != null) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }

            if (outdatedCount > 0 && canRefresh) {
                PrimaryButton(
                    text = pluralStringResource(R.plurals.flashcards_refresh_button, outdatedCount, outdatedCount),
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth()
                )
            }

        }
    }
}

@Composable
private fun GenerateChoices(
    onGenerateFromStudies: (() -> Unit)?,
    onGenerateFromText: (() -> Unit)?,
    onGenerateExamples: () -> Unit
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = MaterialTheme.spacing.small) {

        if (onGenerateFromStudies != null) {
            GenerateChoice(
                stringResource(R.string.flashcards_generate_from_subject),
                stringResource(R.string.flashcards_generate_from_subject_help),
                onGenerateFromStudies
            )
        }

        if (onGenerateFromText != null) {
            GenerateChoice(
                stringResource(R.string.flashcards_generate_from_text),
                stringResource(R.string.flashcards_generate_from_text_help),
                onGenerateFromText
            )
        }

        // Made on the device from the study descriptions; available without an account or network.
        GenerateChoice(
            stringResource(R.string.flashcards_generate_examples),
            stringResource(R.string.flashcards_generate_examples_help),
            onGenerateExamples
        )

        if (onGenerateFromStudies == null && onGenerateFromText == null) {
            Text(
                stringResource(R.string.flashcards_generate_sign_in),
                modifier = Modifier.padding(MaterialTheme.spacing.medium),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

    }
}

@Composable
private fun GenerateChoice(title: String, help: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** [connections] is null while unknown, for example offline; then no link is called disconnected. */
@Composable
internal fun NotionSourcesCard(
    sources: List<SubjectNotionSource>,
    connections: List<NotionConnection>?,
    canLink: Boolean,
    onLink: () -> Unit,
    onUnlink: (SubjectNotionSource) -> Unit,
    emptyText: String = stringResource(R.string.flashcards_notion_sources_empty),
    linkEnabled: Boolean = true
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
            Text(
                stringResource(R.string.flashcards_notion_sources_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (sources.isEmpty()) {
                Text(
                    emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            sources.forEach { source ->
                val connection = connections?.firstOrNull { it.id == source.connectionId }
                val account = when {
                    connection != null -> connection.workspaceName.ifBlank { stringResource(R.string.flashcards_notion_unnamed) }
                    connections != null -> stringResource(R.string.flashcards_notion_disconnected)
                    else -> null
                }
                NotionSourceLine(source, account, disconnected = connections != null && connection == null, onUnlink)
            }

            when {
                !canLink -> Text(
                    stringResource(R.string.flashcards_notion_sources_sign_in),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                sources.size >= MAX_NOTION_FLASHCARD_PAGES -> Text(
                    stringResource(R.string.flashcards_notion_sources_limit, MAX_NOTION_FLASHCARD_PAGES),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                else -> QuietButton(
                    text = stringResource(R.string.flashcards_notion_link_page), onClick = onLink, enabled = linkEnabled
                )
            }
        }
    }
}

@Composable
private fun NotionSourceLine(
    source: SubjectNotionSource,
    account: String?,
    disconnected: Boolean,
    onUnlink: (SubjectNotionSource) -> Unit
) {
    val title = source.pageTitle.ifBlank { stringResource(R.string.flashcards_notion_untitled) }

    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Outlined.Description, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = MaterialTheme.spacing.small)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)

            if (account != null) {
                Text(
                    account,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (disconnected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

        }
        RoundIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(R.string.flashcards_notion_unlink_accessibility, title),
            onClick = { onUnlink(source) },
            iconSize = 18.dp,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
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

/**
 * Chooses the pages of one Notion account for the subject, with the same search and preview as the generation.
 * Pages of other accounts stay linked and count toward the limit.
 */
@Composable
internal fun NotionLinkDialog(
    subject: String,
    sources: List<SubjectNotionSource>,
    notionPageSourceProvider: NotionPageSourceProvider,
    onSave: suspend (String, Map<String, String>) -> Boolean,
    onDismiss: () -> Unit
) {
    val initial = remember(sources) {
        val connectionId = sources.firstOrNull()?.connectionId
        val linked = sources.filter { it.connectionId == connectionId }
        NotionSelection(connectionId, linked.map { it.pageId }, pageTitles = linked.associate { it.pageId to it.pageTitle })
    }
    var selection by remember { mutableStateOf(initial) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val connectionId = selection.connectionId
    val otherPages = sources.count { it.connectionId != connectionId }
    val linkedBefore = sources.filter { it.connectionId == connectionId }.map { it.pageId }.toSet()
    // Pages already linked were shown when they were chosen; a new one is read before it is linked.
    val needsPreview = selection.pageIds.any { it !in linkedBefore } && !selection.previewed

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.flashcards_notion_link_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
            ) {
                NotionSourceSection(
                    subject = subject,
                    notionPageSourceProvider = notionPageSourceProvider,
                    selection = selection,
                    onSelectionChange = {
                        selection = it
                        failed = false
                    },
                    maxPages = (MAX_NOTION_FLASHCARD_PAGES - otherPages).coerceAtLeast(0)
                )
                Text(
                    stringResource(R.string.flashcards_notion_link_privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (failed) {
                    Text(
                        stringResource(R.string.flashcards_notion_link_error, MAX_NOTION_FLASHCARD_PAGES),
                        color = MaterialTheme.colorScheme.error
                    )
                }

            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val id = connectionId ?: return@TextButton
                    saving = true
                    coroutineScope.launch {
                        val pages = selection.pageIds.associateWith { selection.pageTitles[it].orEmpty() }
                        val saved = onSave(id, pages)
                        saving = false

                        if (saved) onDismiss() else failed = true
                    }
                },
                enabled = !saving && connectionId != null && !needsPreview
            ) {
                Text(stringResource(R.string.flashcards_notion_link_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) }
        }
    )
}
