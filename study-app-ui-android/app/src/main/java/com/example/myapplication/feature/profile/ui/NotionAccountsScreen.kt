package com.example.myapplication.feature.profile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.MAX_NOTION_CONNECTIONS
import com.example.myapplication.feature.study.domain.NotionAccountLinks
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.ui.isNotionOffline
import com.example.myapplication.feature.study.ui.notionErrorMessage
import com.example.myapplication.feature.study.ui.rememberNotionAuthorization
import com.example.myapplication.ui.components.BackTitleHeader
import com.example.myapplication.ui.components.ConfirmActionDialog
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.theme.spacing

/**
 * The Notion accounts of the signed-in person: connect another one, or disconnect one. Without network it shows the
 * last list loaded in this session, and connecting or disconnecting waits for the network.
 */
@Composable
internal fun NotionAccountsScreen(
    notionPageSourceProvider: NotionPageSourceProvider,
    notionSources: List<SubjectNotionSource>,
    onBack: () -> Unit
) {
    var connections by remember { mutableStateOf(notionPageSourceProvider.cachedNotionConnections()) }
    var offline by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    var disconnecting by remember { mutableStateOf<NotionConnection?>(null) }
    val authorization = rememberNotionAuthorization(
        notionPageSourceProvider,
        onConnected = { refresh += 1 },
        onError = { error = it }
    )

    LaunchedEffect(notionPageSourceProvider, refresh) {
        loading = true
        val result = notionPageSourceProvider.notionConnections()
        offline = isNotionOffline(result.exceptionOrNull())
        result.onSuccess { connections = it }

        if (result.isFailure && !offline) error = notionErrorMessage(result.exceptionOrNull())

        loading = false
    }

    val actionsEnabled = !offline && !loading && !authorization.busy && !authorization.waiting
    val count = connections?.size

    disconnecting?.let { connection ->
        val links = NotionAccountLinks.of(connection.id, notionSources)
        val message = if (links.pageCount == 0) {
            null
        } else {
            pluralStringResource(
                R.plurals.notion_accounts_disconnect_links, links.pageCount, links.pageCount,
                pluralStringResource(R.plurals.notion_accounts_subjects, links.subjectCount, links.subjectCount)
            )
        }
        ConfirmActionDialog(
            titleResource = R.string.flashcards_notion_disconnect_title,
            messageResource = R.string.flashcards_notion_disconnect_message,
            confirmResource = R.string.flashcards_notion_disconnect,
            onConfirm = {
                val removed = notionPageSourceProvider.disconnectNotion(connection.id).isSuccess

                if (removed) connections = connections?.filterNot { it.id == connection.id }

                removed
            },
            onDismiss = { disconnecting = null },
            message = message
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
                title = stringResource(R.string.notion_accounts_title),
                subtitle = when {
                    count == null -> stringResource(R.string.flashcards_notion_loading)
                    count == 0 -> stringResource(R.string.notion_accounts_none)
                    else -> pluralStringResource(R.plurals.notion_accounts_count, count, count)
                },
                onBack = onBack
            )
        }

        item(key = "help") {
            Text(
                stringResource(R.string.notion_accounts_help),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (offline) {
            item(key = "offline") {
                Text(
                    stringResource(
                        if (connections == null) R.string.notion_accounts_offline_empty else R.string.notion_accounts_offline
                    ),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        items(connections.orEmpty(), key = { it.id }) { connection ->
            NotionAccountCard(
                connection = connection,
                links = NotionAccountLinks.of(connection.id, notionSources),
                enabled = actionsEnabled,
                onDisconnect = { disconnecting = connection }
            )
        }

        item(key = "connect") {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {

                if (authorization.waiting) {
                    Text(stringResource(R.string.flashcards_notion_waiting))
                    TextButton(onClick = authorization::stop) {
                        Text(stringResource(R.string.flashcards_notion_stop_waiting))
                    }
                } else if ((count ?: 0) >= MAX_NOTION_CONNECTIONS) {
                    Text(stringResource(R.string.flashcards_notion_connection_limit, MAX_NOTION_CONNECTIONS))
                } else {
                    SecondaryButton(
                        text = stringResource(R.string.flashcards_notion_connect),
                        onClick = authorization::start,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = actionsEnabled && connections != null
                    )
                }

                if (!offline && connections == null && !loading) {
                    TextButton(onClick = { error = 0; refresh += 1 }) { Text(stringResource(R.string.try_again)) }
                }

                if (error != 0) {
                    Text(stringResource(error), color = MaterialTheme.colorScheme.error)
                }

            }
        }
    }
}

@Composable
private fun NotionAccountCard(
    connection: NotionConnection,
    links: NotionAccountLinks,
    enabled: Boolean,
    onDisconnect: () -> Unit
) {
    val name = connection.workspaceName.ifBlank { stringResource(R.string.flashcards_notion_unnamed) }
    val owner = listOf(connection.ownerName, connection.ownerEmail).filter { it.isNotBlank() }.joinToString(" · ")
    val disconnectLabel = stringResource(R.string.flashcards_notion_disconnect_accessibility, name)
    val linksLine = if (links.pageCount == 0) {
        stringResource(R.string.notion_accounts_no_links)
    } else {
        stringResource(
            R.string.notion_accounts_links,
            pluralStringResource(R.plurals.notion_accounts_pages, links.pageCount, links.pageCount),
            pluralStringResource(R.plurals.notion_accounts_subjects, links.subjectCount, links.subjectCount)
        )
    }

    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            if (owner.isNotBlank()) {
                Text(owner, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Text(linksLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            QuietButton(
                text = stringResource(R.string.flashcards_notion_disconnect),
                onClick = onDisconnect,
                modifier = Modifier.semantics { contentDescription = disconnectLabel },
                enabled = enabled,
                contentColor = MaterialTheme.colorScheme.error
            )
        }
    }
}
