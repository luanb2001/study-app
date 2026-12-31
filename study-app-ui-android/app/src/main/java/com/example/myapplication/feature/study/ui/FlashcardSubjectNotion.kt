package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.MAX_NOTION_FLASHCARD_PAGES
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.theme.spacing
import kotlinx.coroutines.launch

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
                    text = stringResource(R.string.flashcards_notion_link_page),
                    onClick = onLink,
                    enabled = linkEnabled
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
