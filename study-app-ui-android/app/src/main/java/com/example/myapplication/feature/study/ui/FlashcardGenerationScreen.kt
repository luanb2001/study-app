package com.example.myapplication.feature.study.ui

import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.design.PrimaryButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.model.MAX_DESCRIPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import com.example.myapplication.ui.theme.spacing

@Composable
internal fun FlashcardGenerationScreen(
    flashcardGenerator: FlashcardGenerator,
    onSave: suspend (List<StoredFlashcard>) -> Boolean,
    onClose: () -> Unit,
    initialSubject: String = ""
) {
    var subject by rememberSaveable { mutableStateOf(initialSubject) }
    var text by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val trimmedSubject = subject.trim()
    val trimmedText = text.trim()

    if (submitted) {
        GeneratedFlashcardsScreen(
            request = FlashcardGenerationRequest(trimmedSubject, listOfNotNull(trimmedText.takeIf { it.isNotEmpty() })),
            flashcardGenerator = flashcardGenerator,
            onSave = onSave,
            onClose = onClose,
            restartOnRecreation = false
        )
        return
    }

    val subjectValid = isValidStudySubject(trimmedSubject) && '\u0000' !in trimmedSubject
    val textValid = trimmedText.length <= MAX_DESCRIPTION_LENGTH && '\u0000' !in trimmedText
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = LocalFloatingBarClearance.current).padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        Text(stringResource(R.string.flashcards_generate_title), style = MaterialTheme.typography.headlineSmall)
        StudyTextField(
            value = subject,
            onValueChange = { subject = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.sync_field_subject),
            singleLine = true,
            isError = subject.isNotEmpty() && !subjectValid,
            supportingText = stringResource(R.string.study_subject_limit, MAX_SUBJECT_LENGTH))
        StudyTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.flashcards_source_text),
            minLines = 3,
            maxLines = 6,
            isError = !textValid,
            supportingText = stringResource(R.string.flashcards_source_text_hint, MAX_DESCRIPTION_LENGTH))
        Text(stringResource(R.string.flashcards_generation_privacy), style = MaterialTheme.typography.bodySmall)
        PrimaryButton(onClick = { submitted = true }, enabled = subjectValid && textValid) {
            Text(stringResource(R.string.flashcards_generate_submit))
        }
        TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) }
    }
}
