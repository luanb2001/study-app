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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.MAX_NOTION_CONNECTIONS
import com.example.myapplication.feature.study.domain.MAX_NOTION_FLASHCARD_PAGES
import com.example.myapplication.feature.study.domain.NotionAuthorizationStatus
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageReference
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.ui.components.ConfirmActionDialog
import com.example.myapplication.ui.theme.spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val AUTHORIZATION_POLL_MILLIS = 3_000L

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
    var pendingState by rememberSaveable { mutableStateOf<String?>(null) }
    var disconnecting by remember { mutableStateOf<NotionConnection?>(null) }
    var query by rememberSaveable(subject) { mutableStateOf(subject) }
    var pages by remember(selection.connectionId) { mutableStateOf<List<NotionPageReference>?>(null) }
    var previews by remember(selection.connectionId, selection.pageIds) {
        mutableStateOf(emptyList<NotionPagePreview>())
    }
    var busy by remember { mutableStateOf(false) }
    var loadingConnections by remember { mutableStateOf(true) }
    var error by remember { mutableIntStateOf(0) }
    val coroutineScope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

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

    LaunchedEffect(pendingState) {
        val state = pendingState ?: return@LaunchedEffect

        // Polling pauses while the browser is in front and resumes when the person returns.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {

            while (pendingState == state) {
                val result = notionPageSourceProvider.notionAuthorization(state)
                val authorization = result.getOrNull()
                val offline = (result.exceptionOrNull() as? FlashcardGenerationFailure)?.reason ==
                    FlashcardGenerationError.CONNECTION

                if (offline || authorization?.status == NotionAuthorizationStatus.PENDING) {
                    delay(AUTHORIZATION_POLL_MILLIS)
                    continue
                }

                when (authorization?.status) {
                    NotionAuthorizationStatus.CONNECTED -> {
                        error = 0
                        onSelectionChange(NotionSelection(connectionId = authorization.connectionId))
                        refresh += 1
                    }

                    NotionAuthorizationStatus.CANCELLED -> error = R.string.flashcards_notion_cancelled
                    NotionAuthorizationStatus.EXPIRED -> error = R.string.flashcards_notion_expired
                    NotionAuthorizationStatus.FAILED -> error = R.string.flashcards_notion_connect_failed
                    else -> error = notionErrorMessage(result.exceptionOrNull())
                }

                pendingState = null
            }

        }
    }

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

    val enabled = !busy && !loadingConnections && pendingState == null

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

                },
                onDisconnect = { disconnecting = connection }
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

        if (pendingState != null) {
            Text(stringResource(R.string.flashcards_notion_waiting))
            TextButton(onClick = { pendingState = null }) {
                Text(stringResource(R.string.flashcards_notion_stop_waiting))
            }
        } else if (connections.orEmpty().size >= MAX_NOTION_CONNECTIONS) {
            Text(stringResource(R.string.flashcards_notion_connection_limit, MAX_NOTION_CONNECTIONS))
        } else {
            SecondaryButton(
                onClick = {
                    request(notionPageSourceProvider::startNotionAuthorization) { authorization ->
                        try {
                            uriHandler.openUri(authorization.url)
                            pendingState = authorization.state
                        } catch (_: RuntimeException) {
                            error = R.string.flashcards_notion_no_browser
                        }
                    }
                },
                enabled = enabled && connections != null
            ) {
                Text(stringResource(R.string.flashcards_notion_connect))
            }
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

        if (busy || loadingConnections) {
            Text(stringResource(R.string.flashcards_notion_loading))
        }

        if (error != 0) {
            Text(stringResource(error), color = MaterialTheme.colorScheme.error)
        }
    }

    disconnecting?.let { connection ->
        ConfirmActionDialog(
            titleResource = R.string.flashcards_notion_disconnect_title,
            messageResource = R.string.flashcards_notion_disconnect_message,
            confirmResource = R.string.flashcards_notion_disconnect,
            onConfirm = {
                val removed = notionPageSourceProvider.disconnectNotion(connection.id).isSuccess

                if (removed) {
                    connections = connections?.filterNot { it.id == connection.id }

                    if (selection.connectionId == connection.id) onSelectionChange(NotionSelection())
                }

                removed
            },
            onDismiss = { disconnecting = null }
        )
    }
}

@Composable
private fun NotionConnectionItem(
    connection: NotionConnection,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onDisconnect: () -> Unit
) {
    val name = connection.workspaceName.ifBlank { stringResource(R.string.flashcards_notion_unnamed) }
    val owner = listOf(connection.ownerName, connection.ownerEmail).filter { it.isNotBlank() }.joinToString(" · ")
    val disconnectLabel = stringResource(R.string.flashcards_notion_disconnect_accessibility, name)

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
        TextButton(
            onClick = onDisconnect,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = disconnectLabel }
        ) {
            Text(stringResource(R.string.flashcards_notion_disconnect))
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

private fun notionErrorMessage(failure: Throwable?): Int =
    when ((failure as? FlashcardGenerationFailure)?.reason) {
        FlashcardGenerationError.CONNECTION -> R.string.flashcards_generation_connection
        FlashcardGenerationError.SESSION -> R.string.flashcards_notion_session
        FlashcardGenerationError.NOTION_RECONNECT -> R.string.flashcards_notion_reconnect
        FlashcardGenerationError.NOTION_MISSING -> R.string.flashcards_notion_missing
        else -> R.string.flashcards_notion_unavailable
    }
