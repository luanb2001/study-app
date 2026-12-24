package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerationPlan
import com.example.myapplication.feature.study.domain.FlashcardGenerationQuota
import com.example.myapplication.feature.study.domain.FlashcardMaterialSize
import com.example.myapplication.ui.design.DueTag
import com.example.myapplication.ui.design.DueTagKind
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.SurfaceTone
import com.example.myapplication.ui.theme.spacing

/**
 * How many questions to generate. Each choice says what it does and how many of the day's free generations it
 * uses, since "all the content" may use several. With [size], a choice the material cannot fill is turned off
 * and "all the content" says about how many questions it makes. [quota] is shown when the server could tell it.
 */
@Composable
internal fun FlashcardPlanChoice(
    selected: FlashcardGenerationPlan,
    onSelect: (FlashcardGenerationPlan) -> Unit,
    quota: FlashcardGenerationQuota?,
    size: FlashcardMaterialSize? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        Text(stringResource(R.string.flashcards_plan_title), style = MaterialTheme.typography.titleMedium)
        Column(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
        ) {
            FlashcardGenerationPlan.entries.forEach { plan ->
                FlashcardPlanOption(plan, plan == selected, size) { onSelect(plan) }
            }
        }

        if (quota != null) {
            Text(
                stringResource(R.string.flashcards_plan_quota, quota.remaining, quota.dailyLimit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (selected.calls(size) > quota.remaining) {
                Text(
                    stringResource(R.string.flashcards_plan_quota_short),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

        }
    }
}

@Composable
private fun FlashcardPlanOption(
    plan: FlashcardGenerationPlan, selected: Boolean, size: FlashcardMaterialSize?, onSelect: () -> Unit
) {
    val maxCards = plan.maxCards
    val fits = plan.fits(size)
    val calls = plan.calls(size)
    val (title, help) = when (plan) {
        FlashcardGenerationPlan.UP_TO_10 -> R.string.flashcards_plan_up_to to R.string.flashcards_plan_help_10
        FlashcardGenerationPlan.UP_TO_20 -> R.string.flashcards_plan_up_to to R.string.flashcards_plan_help_20
        FlashcardGenerationPlan.UP_TO_30 -> R.string.flashcards_plan_up_to to R.string.flashcards_plan_help_30
        FlashcardGenerationPlan.ALL_CONTENT -> R.string.flashcards_plan_all to R.string.flashcards_plan_help_all
    }
    val cost = if (plan == FlashcardGenerationPlan.ALL_CONTENT && size == null) {
        pluralStringResource(R.plurals.flashcards_plan_cost_up_to, calls, calls)
    } else {
        pluralStringResource(R.plurals.flashcards_plan_cost, calls, calls)
    }
    val helpText = when {
        !fits && maxCards != null -> stringResource(R.string.flashcards_plan_too_little, maxCards)
        plan == FlashcardGenerationPlan.ALL_CONTENT && size != null ->
            pluralStringResource(R.plurals.flashcards_plan_help_all_estimate, size.estimatedCards, size.estimatedCards)
        else -> stringResource(help)
    }

    SurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = fits, role = Role.RadioButton, onClick = onSelect),
        tone = if (selected) SurfaceTone.TONAL else SurfaceTone.RAISED,
        contentPadding = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(MaterialTheme.spacing.small),
            verticalAlignment = Alignment.Top
        ) {
            RadioButton(selected = selected, onClick = null, enabled = fits,
                modifier = Modifier.padding(MaterialTheme.spacing.small))
            Column(
                modifier = Modifier.padding(vertical = MaterialTheme.spacing.small).padding(end = MaterialTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)
            ) {
                // A choice the material cannot fill stays in the list, dimmed, with the reason written out.
                val color = if (fits) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant
                Text(
                    if (maxCards == null) stringResource(title) else stringResource(title, maxCards),
                    style = MaterialTheme.typography.titleSmall,
                    color = color
                )
                Text(helpText, style = MaterialTheme.typography.bodySmall, color = color)

                if (fits) {
                    DueTag(text = cost, kind = DueTagKind.NEUTRAL)
                }

            }
        }
    }
}
