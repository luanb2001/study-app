package com.example.myapplication.feature.study.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardRefreshChange
import com.example.myapplication.feature.study.domain.FlashcardSourceCheck
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.ui.components.BackTitleHeader
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.rememberLocalSaveAction
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.theme.spacing

/** What came back for the cards of a subject: the proposed changes, and the first failure, if any. */
private class RefreshResult(val changes: List<FlashcardRefreshChange>, val failure: Throwable?)

/**
 * Reads again each page whose cards are outdated and shows, card by card, what Gemini proposes, before and
 * after. Nothing is saved until the person confirms; a correction or removal left unchecked keeps the card as
 * it is and only stops marking it.
 */
@Composable
internal fun FlashcardRefreshScreen(
    subject: String,
    batches: List<Pair<NotionPageLink, List<StoredFlashcard>>>,
    pageTitles: Map<String, String>,
    flashcardGenerator: FlashcardGenerator,
    onApply: suspend (List<FlashcardRefreshChange>) -> Boolean,
    onFailure: (String) -> Unit,
    onClose: () -> Unit
) {
    val failureMessage = refreshFailureMessage()
    val result by produceState<RefreshResult?>(null, batches) {
        val changes = mutableListOf<FlashcardRefreshChange>()
        var failure: Throwable? = null

        // One Gemini call per page; a failure stops the rest, since it is usually the network or the quota.
        for ((page, cards) in batches) {
            val refresh = flashcardGenerator.refreshFlashcards(subject, page, cards)
                .onFailure { failure = it }
                .getOrNull() ?: break
            changes += FlashcardSourceCheck.changes(cards, refresh)
        }

        this.value = RefreshResult(changes, failure)
    }
    val loaded = result

    LaunchedEffect(loaded) {

        if (loaded != null && loaded.changes.isEmpty()) {
            onFailure(failureMessage(loaded.failure))
        }

    }

    // Corrections and removals start chosen; the person unchecks the ones to leave as they are.
    val chosen = remember(loaded) { mutableStateMapOf<String, Boolean>() }
    val changes = loaded?.changes.orEmpty()
    val edits = changes.filterNot { it.keepsContent }
    val kept = changes.filter { it.keepsContent }
    val selectedCount = edits.count { chosen[it.original.id] != false }
    val action = rememberLocalSaveAction(
        save = { onApply(changes.map { if (chosen[it.original.id] != false) it else it.declined() }) },
        onSaved = onClose
    )
    BackHandler(enabled = !action.saving, onBack = onClose)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = MaterialTheme.spacing.large),
        contentPadding = PaddingValues(
            top = MaterialTheme.spacing.large,
            bottom = MaterialTheme.spacing.large + LocalFloatingBarClearance.current
        ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
    ) {
        item {
            BackTitleHeader(
                title = stringResource(R.string.flashcards_refresh_title),
                subtitle = subject,
                onBack = { if (!action.saving) onClose() }
            )
        }

        if (loaded == null || changes.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        stringResource(R.string.flashcards_refresh_reading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { QuietButton(text = stringResource(R.string.cancel), onClick = onClose) }
            return@LazyColumn
        }

        item {
            Text(
                stringResource(
                    R.string.flashcards_refresh_help,
                    batches.map { pageTitles[it.first.pageId].orEmpty() }.filter { it.isNotBlank() }.distinct()
                        .joinToString().ifBlank { stringResource(R.string.flashcards_notion_untitled) }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        loaded.failure?.let { failure ->
            item {
                Text(failureMessage(failure), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }

        items(edits, key = { it.original.id }) { change ->
            RefreshChangeCard(
                change = change,
                selected = chosen[change.original.id] != false,
                enabled = !action.saving,
                onSelectedChange = { chosen[change.original.id] = it }
            )
        }

        if (kept.isNotEmpty()) {
            item(key = "kept") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        pluralStringResource(R.plurals.flashcards_refresh_kept, kept.size, kept.size),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    kept.forEach { change ->
                        Text(change.original.question, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                LocalSaveFeedback(action, R.string.study_change_save_error)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuietButton(
                        text = stringResource(R.string.cancel), onClick = onClose,
                        modifier = Modifier.weight(1f), enabled = !action.saving
                    )
                    PrimaryButton(
                        text = if (selectedCount > 0) {
                            pluralStringResource(R.plurals.flashcards_refresh_apply, selectedCount, selectedCount)
                        } else {
                            stringResource(R.string.flashcards_refresh_confirm)
                        },
                        onClick = action::submit,
                        modifier = Modifier.weight(2f),
                        enabled = !action.saving
                    )
                }
            }
        }
    }
}

@Composable
private fun RefreshChangeCard(
    change: FlashcardRefreshChange,
    selected: Boolean,
    enabled: Boolean,
    onSelectedChange: (Boolean) -> Unit
) {
    val replacement = change.replacement
    val includeLabel = stringResource(R.string.flashcard_include_accessibility, change.original.question)

    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            Text(
                stringResource(if (replacement == null) R.string.flashcards_refresh_remove else R.string.flashcards_refresh_update),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (replacement == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            CardVersion(
                label = stringResource(
                    if (replacement == null) R.string.flashcards_refresh_removed_label else R.string.flashcards_refresh_before
                ),
                card = change.original,
                struck = replacement != null,
                after = false
            )

            if (replacement != null) {
                CardVersion(stringResource(R.string.flashcards_refresh_after), replacement, struck = false, after = true)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = onSelectedChange)
                    .semantics { contentDescription = includeLabel },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
            ) {
                Checkbox(checked = selected, onCheckedChange = null, enabled = enabled)
                Text(stringResource(R.string.flashcard_include), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun CardVersion(label: String, card: StoredFlashcard, struck: Boolean, after: Boolean) {
    val colors = MaterialTheme.colorScheme
    val container = if (after) colors.primaryContainer else colors.surfaceContainerHigh
    val content = if (after) colors.onPrimaryContainer else colors.onSurfaceVariant
    val decoration = if (struck) TextDecoration.LineThrough else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(container, MaterialTheme.shapes.medium)
            .padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = content)
        Text(card.question, style = MaterialTheme.typography.bodyMedium, color = content, textDecoration = decoration)
        Text(
            card.shortAnswer ?: card.answer,
            style = MaterialTheme.typography.bodyMedium,
            color = content,
            fontWeight = if (after) FontWeight.Bold else null,
            textDecoration = decoration
        )
    }
}

/** The quota keeps the cards marked; the message says when to try again. */
@Composable
private fun refreshFailureMessage(): (Throwable?) -> String {
    val quotaToday = stringResource(R.string.flashcards_refresh_quota_today)
    val quotaSoon = stringResource(R.string.flashcards_refresh_quota_soon)
    val connection = stringResource(R.string.flashcards_refresh_offline)
    val missing = stringResource(R.string.flashcards_refresh_no_access)
    val reconnect = stringResource(R.string.flashcards_notion_reconnect)
    val session = stringResource(R.string.flashcards_notion_session)
    val other = stringResource(R.string.flashcards_refresh_failed)

    return { failure ->
        val generation = failure as? FlashcardGenerationFailure

        when (generation?.reason) {
            FlashcardGenerationError.QUOTA ->
                if (generation.retryAtMillis - SystemClock.elapsedRealtime() > QUOTA_TODAY_MILLIS) quotaToday else quotaSoon
            FlashcardGenerationError.CONNECTION -> connection
            FlashcardGenerationError.NOTION_MISSING -> missing
            FlashcardGenerationError.NOTION_RECONNECT -> reconnect
            FlashcardGenerationError.SESSION -> session
            else -> other
        }
    }
}

/** A wait longer than this is the daily quota, not the minute between requests. */
private const val QUOTA_TODAY_MILLIS = 10 * 60 * 1_000L
