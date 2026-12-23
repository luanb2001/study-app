package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardChoices
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.theme.spacing

private val LETTERS = listOf("A", "B", "C", "D")

internal fun choiceLetter(index: Int): String = LETTERS.getOrElse(index) { (index + 1).toString() }

private enum class ChoiceLook { IDLE, SELECTED, RIGHT, WRONG, DIMMED }

/**
 * The four choices. Before [confirmed] one can be picked and changed; after it the right
 * choice and a wrong pick are marked by icon and color, so color is never the only cue.
 */
@Composable
internal fun FlashcardChoiceList(
    choices: FlashcardChoices,
    selected: String?,
    confirmed: Boolean,
    onSelect: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        choices.options.forEachIndexed { index, option ->
            val look = when {
                confirmed && index == choices.correctIndex -> ChoiceLook.RIGHT
                confirmed && option == selected -> ChoiceLook.WRONG
                confirmed -> ChoiceLook.DIMMED
                option == selected -> ChoiceLook.SELECTED
                else -> ChoiceLook.IDLE
            }
            FlashcardChoiceRow(choiceLetter(index), option, look, enabled = !confirmed) { onSelect(option) }
        }
    }
}

@Composable
private fun FlashcardChoiceRow(letter: String, text: String, look: ChoiceLook, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (container, content, border) = when (look) {
        ChoiceLook.IDLE -> Triple(colors.surfaceContainerLowest, colors.onSurface, colors.outlineVariant)
        ChoiceLook.SELECTED -> Triple(colors.surfaceContainerLowest, colors.onSurface, colors.onSurface)
        ChoiceLook.RIGHT -> Triple(colors.primaryContainer, colors.onPrimaryContainer, colors.primary)
        ChoiceLook.WRONG -> Triple(colors.errorContainer, colors.onErrorContainer, colors.error)
        ChoiceLook.DIMMED -> Triple(colors.surfaceVariant, colors.onSurfaceVariant, Color.Transparent)
    }
    val (badge, onBadge) = when (look) {
        ChoiceLook.IDLE -> colors.surfaceVariant to colors.onSurface
        ChoiceLook.DIMMED -> colors.outlineVariant to colors.onSurfaceVariant
        ChoiceLook.SELECTED -> colors.onSurface to colors.surfaceContainerLowest
        ChoiceLook.RIGHT -> colors.primary to colors.onPrimary
        ChoiceLook.WRONG -> colors.error to colors.onError
    }
    val state = when (look) {
        ChoiceLook.RIGHT -> stringResource(R.string.flashcard_choice_correct_accessibility)
        ChoiceLook.WRONG -> stringResource(R.string.flashcard_choice_wrong_accessibility)
        else -> null
    }
    val shape = MaterialTheme.shapes.medium

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(container, shape)
            .border(2.dp, border, shape)
            .selectable(
                selected = look == ChoiceLook.SELECTED || look == ChoiceLook.WRONG,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics { state?.let { stateDescription = it } }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            // The letter is for the eye; a screen reader reads the choice and, after confirming, its state.
            modifier = Modifier.size(32.dp).background(badge, CircleShape).clearAndSetSemantics { },
            contentAlignment = Alignment.Center
        ) {
            when (look) {
                ChoiceLook.RIGHT -> Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = onBadge)
                ChoiceLook.WRONG -> Icon(Icons.Filled.Close, null, Modifier.size(18.dp), tint = onBadge)
                else -> Text(letter, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold,
                    color = onBadge)
            }
        }
        Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold, color = content)
    }
}

/** Says whether the pick was right and, when it was not, which choice was. */
@Composable
internal fun FlashcardChoiceFeedback(choices: FlashcardChoices, selected: String?, fullAnswer: String? = null) {
    val right = selected == choices.options[choices.correctIndex]
    val colors = MaterialTheme.colorScheme
    val container = if (right) colors.primaryContainer else colors.errorContainer
    val content = if (right) colors.onPrimaryContainer else colors.onErrorContainer
    val title = if (right) {
        stringResource(R.string.flashcard_choice_right)
    } else {
        stringResource(
            R.string.flashcard_choice_right_answer,
            choiceLetter(choices.correctIndex), choices.options[choices.correctIndex]
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(container, MaterialTheme.shapes.medium)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = content)

        if (!right) {
            Text(stringResource(R.string.flashcard_choice_wrong_help), style = MaterialTheme.typography.bodyMedium,
                color = content)
        }

        // The right choice was a short version; the card's own answer comes after choosing.
        fullAnswer?.let { answer ->
            Text(
                stringResource(R.string.flashcard_full_answer),
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = content
            )
            Text(answer, style = MaterialTheme.typography.bodyMedium, color = content)
        }

    }
}

/**
 * The actions under the choices. A right pick asks how sure the user was, so a guess still
 * counts as Difícil; a wrong pick counts as Errei.
 */
@Composable
internal fun FlashcardChoiceActions(
    choices: FlashcardChoices,
    selected: String?,
    confirmed: Boolean,
    onConfirm: () -> Unit,
    onRateCard: (ReviewDifficulty) -> Unit
) {
    when {
        !confirmed -> {
            Text(
                text = stringResource(R.string.flashcard_choice_hint),
                modifier = Modifier.fillMaxWidth().padding(bottom = MaterialTheme.spacing.small),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PrimaryButton(onClick = onConfirm, modifier = Modifier.fillMaxWidth(), enabled = selected != null) {
                Text(stringResource(R.string.flashcard_confirm_choice))
            }
        }

        selected == choices.options[choices.correctIndex] -> {
            Text(
                text = stringResource(R.string.flashcard_difficulty_prompt),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.small),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SecondaryButton(onClick = { onRateCard(ReviewDifficulty.HARD) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.flashcard_choice_hard), style = MaterialTheme.typography.labelLarge)
                }
                PrimaryButton(onClick = { onRateCard(ReviewDifficulty.EASY) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.flashcard_choice_easy), style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        else -> PrimaryButton(onClick = { onRateCard(ReviewDifficulty.AGAIN) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.flashcard_next))
        }
    }
}
