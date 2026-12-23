package com.example.myapplication.feature.study.ui

import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.SecondaryButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.MAX_NOTION_FLASHCARD_PAGES
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageReference
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.ui.theme.spacing
import kotlinx.coroutines.launch


/**
 * The pages always belong to [connectionId]. They may be sent only after their current text was shown.
 * [pageTitles] keeps the title of each chosen page, to show the link later without opening Notion.
 */
internal data class NotionSelection(
    val connectionId: String? = null,
    val pageIds: List<String> = emptyList(),
    val previewed: Boolean = false,
    val pageTitles: Map<String, String> = emptyMap()
)

@Composable
internal fun NotionSourceSection(
    subject: String,
    notionPageSourceProvider: NotionPageSourceProvider,
    selection: NotionSelection,
    onSelectionChange: (NotionSelection) -> Unit,
    maxPages: Int = MAX_NOTION_FLASHCARD_PAGES
) {
    var connections by remember { mutableStateOf<List<NotionConnection>?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var query by rememberSaveable(subject) { mutableStateOf(subject) }
    var pages by remember(selection.connectionId) { mutableStateOf<List<NotionPageReference>?>(null) }
    var previews by remember(selection.connectionId, selection.pageIds) {
        mutableStateOf(emptyList<NotionPagePreview>())
    }
    var busy by remember { mutableStateOf(false) }
    var loadingConnections by remember { mutableStateOf(true) }
    var error by remember { mutableIntStateOf(0) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(notionPageSourceProvider, refresh) {
        loadingConnections = true
        val result = notionPageSourceProvider.notionConnections()
        val loaded = result.getOrNull()

        if (loaded == null) {
            error = notionErrorMessage(result.exceptionOrNull())
        } else {
            connections = loaded

            if (loaded.none { it.id == selection.connectionId }) {
                onSelectionChange(NotionSelection(connectionId = loaded.singleOrNull()?.id))
            }
        }

        loadingConnections = false
    }

    val authorization = rememberNotionAuthorization(
        notionPageSourceProvider,
        onConnected = { connectionId ->
            onSelectionChange(NotionSelection(connectionId = connectionId))
            refresh += 1
        },
        onError = { error = it }
    )

    fun <T> request(call: suspend () -> Result<T>, onSuccess: (T) -> Unit) {
        busy = true
        error = 0
        coroutineScope.launch {
            val result = call()
            result.onSuccess(onSuccess).onFailure { failure ->
                error = notionErrorMessage(failure)

                if ((failure as? FlashcardGenerationFailure)?.reason == FlashcardGenerationError.NOTION_MISSING) {
                    refresh += 1
                }
            }
            busy = false
        }
    }

    val enabled = !busy && !loadingConnections && !authorization.busy && !authorization.waiting

    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        Text(stringResource(R.string.flashcards_notion_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.flashcards_notion_choose),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        connections.orEmpty().forEach { connection ->
            NotionConnectionItem(
                connection = connection,
                selected = connection.id == selection.connectionId,
                enabled = enabled,
                onSelect = {

                    if (connection.id != selection.connectionId) {
                        error = 0
                        onSelectionChange(NotionSelection(connectionId = connection.id))
                    }

                }
            )
        }

        if (connections?.isEmpty() == true) {
            Text(
                stringResource(R.string.flashcards_notion_no_connections),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (connections == null && !loadingConnections) {
            TextButton(onClick = { error = 0; refresh += 1 }) { Text(stringResource(R.string.try_again)) }
        }

        if (authorization.waiting) {
            Text(stringResource(R.string.flashcards_notion_waiting))
            TextButton(onClick = authorization::stop) {
                Text(stringResource(R.string.flashcards_notion_stop_waiting))
            }
        } else if (connections?.isEmpty() == true) {
            // Other accounts are added and removed in Profile → Notion accounts.
            SecondaryButton(onClick = authorization::start, enabled = enabled) {
                Text(stringResource(R.string.flashcards_notion_connect))
            }
        } else if (connections != null) {
            Text(
                stringResource(R.string.flashcards_notion_manage_in_profile),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val connectionId = selection.connectionId?.takeIf { id -> connections.orEmpty().any { it.id == id } }

        if (connectionId != null) {
            StudyTextField(
                value = query,
                onValueChange = { query = it.take(MAX_SUBJECT_LENGTH) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.flashcards_notion_search_hint),
                singleLine = true
            )
            Text(
                stringResource(R.string.flashcards_notion_search_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PrimaryButton(
                onClick = {
                    request({ notionPageSourceProvider.searchNotionPages(connectionId, query.trim()) }) { pages = it }
                },
                enabled = enabled
            ) {
                Text(stringResource(R.string.flashcards_notion_search))
            }

            if (pages?.isEmpty() == true) {
                Text(
                    stringResource(R.string.flashcards_notion_no_pages),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            pages.orEmpty().forEach { page ->
                NotionPageItem(
                    page = page,
                    selected = page.id in selection.pageIds,
                    enabled = enabled && (page.id in selection.pageIds ||
                        selection.pageIds.size < maxPages),
                    onSelectedChange = { selected ->
                        val pageIds = if (selected) selection.pageIds + page.id else selection.pageIds - page.id
                        val titles = (selection.pageTitles + (page.id to page.title)).filterKeys { it in pageIds }
                        onSelectionChange(NotionSelection(connectionId, pageIds, pageTitles = titles))
                    }
                )
            }

            Text(
                stringResource(
                    R.string.flashcards_notion_selected, selection.pageIds.size, maxPages
                ),
                style = MaterialTheme.typography.bodySmall
            )

            if (selection.pageIds.isNotEmpty()) {
                PrimaryButton(
                    onClick = {
                        request({
                            notionPageSourceProvider.previewNotionPages(connectionId, selection.pageIds)
                        }) {
                            previews = it
                            val titles = selection.pageTitles + it.associate { preview -> preview.id to preview.title }
                            onSelectionChange(selection.copy(previewed = true, pageTitles = titles))
                        }
                    },
                    enabled = enabled
                ) {
                    Text(stringResource(R.string.flashcards_notion_preview))
                }
                TextButton(
                    onClick = { onSelectionChange(NotionSelection(connectionId)) },
                    enabled = enabled
                ) {
                    Text(stringResource(R.string.flashcards_notion_clear))
                }
            }

            previews.forEach { NotionPreviewItem(it) }

            if (selection.pageIds.isNotEmpty()) {
                Text(
                    stringResource(R.string.flashcards_notion_privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (busy || loadingConnections || authorization.busy) {
            Text(stringResource(R.string.flashcards_notion_loading))
        }

        if (error != 0) {
            Text(stringResource(error), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun NotionConnectionItem(
    connection: NotionConnection,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit
) {
    val name = connection.workspaceName.ifBlank { stringResource(R.string.flashcards_notion_unnamed) }
    val owner = listOf(connection.ownerName, connection.ownerEmail).filter { it.isNotBlank() }.joinToString(" · ")

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = null, enabled = enabled,
                modifier = Modifier.padding(MaterialTheme.spacing.small))
            Column {
                Text(name, style = MaterialTheme.typography.titleSmall)

                if (owner.isNotBlank()) {
                    Text(
                        owner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

            }
        }
    }
}

@Composable
private fun NotionPageItem(
    page: NotionPageReference,
    selected: Boolean,
    enabled: Boolean,
    onSelectedChange: (Boolean) -> Unit
) {
    val selectLabel = stringResource(R.string.flashcards_notion_select_page, page.title)

    Row(modifier = Modifier.fillMaxWidth()) {
        Checkbox(
            checked = selected,
            enabled = enabled,
            onCheckedChange = onSelectedChange,
            modifier = Modifier.semantics { contentDescription = selectLabel }
        )
        Column(modifier = Modifier.padding(vertical = MaterialTheme.spacing.small)) {
            Text(page.title, style = MaterialTheme.typography.titleSmall)

            if (page.lastEditedTime.isNotBlank()) {
                Text(
                    page.lastEditedTime,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

        }
    }
}

@Composable
private fun NotionPreviewItem(page: NotionPagePreview) {
    SurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
        Column(
            modifier = Modifier.padding(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)
        ) {
            Text(page.title, style = MaterialTheme.typography.titleSmall)
            Text(page.content.ifBlank { stringResource(R.string.flashcards_notion_preview_empty) })

            if (page.truncated) {
                Text(
                    stringResource(R.string.flashcards_notion_truncated),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

        }
    }
}
