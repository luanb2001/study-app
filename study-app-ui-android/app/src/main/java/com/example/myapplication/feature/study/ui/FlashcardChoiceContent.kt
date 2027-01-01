package com.example.myapplication.feature.study.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.example.myapplication.ui.design.StudyMotion
import com.example.myapplication.ui.design.rememberReducedMotion
import com.example.myapplication.ui.theme.spacing

private val LETTERS = listOf("A", "B", "C", "D")

internal fun choiceLetter(index: Int): String = LETTERS.getOrElse(index) { (index + 1).toString() }

private enum class ChoiceLook { IDLE, SELECTED, RIGHT, WRONG, DIMMED }

@Composable
internal fun FlashcardChoiceList(
    choices: FlashcardChoices,
    selected: String?,
    confirmed: Boolean,
    onSelect: (String) -> Unit
) {
    // The right choice and the chosen one explain themselves; the others open on request.
    var openedOthers by rememberSaveable(choices) { mutableStateOf(emptyList<Int>()) }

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
            val explanation = choices.explanations.getOrNull(index).takeIf { confirmed }
            val opensOnRequest = look == ChoiceLook.DIMMED && explanation != null

            FlashcardChoiceRow(
                letter = choiceLetter(index),
                text = option,
                look = look,
                enabled = !confirmed || opensOnRequest,
                explanation = explanation,
                explanationOpen = !opensOnRequest || index in openedOthers,
                announced = confirmed && option == selected && explanation != null
            ) {
                when {
                    !opensOnRequest -> onSelect(option)
                    index in openedOthers -> openedOthers = openedOthers - index
                    else -> openedOthers = openedOthers + index
                }
            }
        }
    }
}

@Composable
private fun FlashcardChoiceRow(
    letter: String,
    text: String,
    look: ChoiceLook,
    enabled: Boolean,
    explanation: String?,
    explanationOpen: Boolean,
    announced: Boolean,
    onClick: () -> Unit
) {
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
    val opensOnRequest = look == ChoiceLook.DIMMED && explanation != null
    val whyLabel = stringResource(
        if (explanationOpen) R.string.flashcard_choice_hide_why else R.string.flashcard_choice_why
    )
    val interaction = if (opensOnRequest) {
        Modifier.clickable(onClickLabel = whyLabel, role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(
            selected = look == ChoiceLook.SELECTED || look == ChoiceLook.WRONG,
            enabled = enabled,
            role = Role.RadioButton,
            onClick = onClick
        )
    }
    val resize = if (rememberReducedMotion()) {
        Modifier
    } else {
        Modifier.animateContentSize(tween(StudyMotion.SELECTION_MILLIS, easing = StudyMotion.EaseOut))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(container, shape)
            .border(2.dp, border, shape)
            .then(interaction)
            .semantics {
                state?.let { stateDescription = it }

                if (announced) liveRegion = LiveRegionMode.Polite
            }
            .then(resize)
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
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = content)

            if (explanation != null && explanationOpen) {
                Text(explanation, style = MaterialTheme.typography.bodyMedium, color = content)
            }
        }

        if (opensOnRequest) {
            // The click label already says it to a screen reader.
            Text(whyLabel, modifier = Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelLarge,
                color = content)
        }
    }
}

@Composable
internal fun FlashcardChoiceFeedback(choices: FlashcardChoices, selected: String?, fullAnswer: String? = null) {
    val explained = choices.explanations.isNotEmpty()

    // The choices already show the result and the reasons; only the full answer is still missing.
    if (explained && fullAnswer == null) return

    val right = explained || selected == choices.options[choices.correctIndex]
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
        if (!explained) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = content)
        }

        if (!explained && !right) {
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

        else -> {
            if (choices.explanations.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.flashcard_choice_wrong_help),
                    modifier = Modifier.fillMaxWidth().padding(bottom = MaterialTheme.spacing.small),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PrimaryButton(onClick = { onRateCard(ReviewDifficulty.AGAIN) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.flashcard_next))
            }
        }
    }
}
