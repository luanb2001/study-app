package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardStudyAvailability
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing

internal enum class StudyMethod(val label: Int) {
    POMODORO(R.string.study_method_pomodoro),
    FLASHCARDS(R.string.study_method_flashcards)
}

/** Both methods side by side. Flashcards stays visible when it is not available, so it can be discovered. */
@Composable
internal fun StudyMethodChoice(selected: StudyMethod, flashcardsEnabled: Boolean, onSelect: (StudyMethod) -> Unit) {
    val colors = MaterialTheme.colorScheme

    Surface(shape = CircleShape, color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {

            StudyMethod.entries.forEach { method ->
                val enabled = method == StudyMethod.POMODORO || flashcardsEnabled
                val isSelected = method == selected

                Surface(
                    shape = CircleShape,
                    color = if (isSelected) colors.primary else colors.surfaceContainerHigh,
                    contentColor = if (isSelected) colors.onPrimary else colors.onSurface,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .selectable(isSelected, enabled, Role.RadioButton) { onSelect(method) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(method.label),
                            modifier = Modifier.alpha(if (enabled) 1f else DISABLED_ALPHA),
                            style = StudyTextStyles.button
                        )
                    }
                }
            }

        }
    }
}

/** What the subject offers for flashcards, or what is missing. */
@Composable
internal fun FlashcardAvailabilityMessage(availability: FlashcardStudyAvailability, onRetry: () -> Unit) {
    val text = when (availability) {
        is FlashcardStudyAvailability.SavedCards -> stringResource(R.string.study_flashcards_saved)
        is FlashcardStudyAvailability.Material -> pluralStringResource(
            R.plurals.study_flashcards_estimate, availability.estimatedCards, availability.estimatedCards
        )
        is FlashcardStudyAvailability.SignedOut -> stringResource(R.string.study_flashcards_signed_out)
        is FlashcardStudyAvailability.NoMaterial -> stringResource(R.string.study_flashcards_no_material)
        is FlashcardStudyAvailability.TooLittle -> stringResource(R.string.study_flashcards_too_little)
        is FlashcardStudyAvailability.Checking -> stringResource(R.string.study_flashcards_checking)
        is FlashcardStudyAvailability.CheckFailed -> stringResource(notionErrorMessage(availability.failure))
    }

    Column {
        Text(
            text,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // The page may have been filled in Notion while this screen was open.
        if (availability is FlashcardStudyAvailability.TooLittle || availability is FlashcardStudyAvailability.CheckFailed) {
            QuietButton(text = stringResource(R.string.study_flashcards_check_again), onClick = onRetry)
        }
    }
}

private const val DISABLED_ALPHA = 0.45f
