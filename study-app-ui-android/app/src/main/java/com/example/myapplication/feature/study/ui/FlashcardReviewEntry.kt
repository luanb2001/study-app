package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.repository.StudyRepository

/** Asks once before sending study data. Without permission, the review uses only the saved cards. */
@Composable
internal fun FlashcardReviewEntry(
    subject: String,
    studyRepository: StudyRepository,
    flashcardGenerator: FlashcardGenerator?,
    hasSavedFlashcards: Boolean,
    isConsentGranted: () -> Boolean,
    onConsentGranted: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    var granted by rememberSaveable(subject) { mutableStateOf(isConsentGranted()) }
    var savedOnly by rememberSaveable(subject) { mutableStateOf(false) }

    if (flashcardGenerator != null && !granted && !savedOnly) {
        FlashcardPrivacyDialog(
            confirmResource = R.string.flashcards_privacy_accept,
            onConfirm = {
                onConsentGranted()
                granted = true
            },
            onDismiss = onBack,
            dismissResource = if (hasSavedFlashcards) R.string.flashcards_use_saved_only else R.string.cancel,
            onDecline = { if (hasSavedFlashcards) savedOnly = true else onBack() }
        )
    } else {
        FlashcardReviewScreen(
            subject = subject,
            studyRepository = studyRepository,
            flashcardGenerator = flashcardGenerator.takeIf { granted },
            onBack = onBack,
            onFinish = onFinish
        )
    }

}

@Composable
internal fun FlashcardPrivacyDialog(
    confirmResource: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissResource: Int? = null,
    onDecline: () -> Unit = onDismiss
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.flashcards_privacy_title)) },
        text = {
            Text(
                text = stringResource(R.string.flashcards_privacy_description),
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(confirmResource)) }
        },
        dismissButton = {

            if (dismissResource != null) {
                TextButton(onClick = onDecline) { Text(stringResource(dismissResource)) }
            }

        }
    )
}
