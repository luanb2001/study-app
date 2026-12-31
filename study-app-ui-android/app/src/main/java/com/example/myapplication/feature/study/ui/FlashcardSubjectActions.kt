package com.example.myapplication.feature.study.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.SurfaceTone
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.theme.spacing

@Composable
internal fun RefreshNotice(
    outdatedCount: Int,
    pageTitles: List<String>,
    message: String?,
    canRefresh: Boolean,
    onRefresh: () -> Unit
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth(), tone = SurfaceTone.ATTENTION) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {

            if (outdatedCount > 0) {
                Text(
                    pluralStringResource(R.plurals.flashcards_refresh_notice, outdatedCount, outdatedCount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(
                        R.string.flashcards_refresh_notice_help,
                        pageTitles.joinToString().ifBlank { stringResource(R.string.flashcards_notion_untitled) }
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (message != null) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }

            if (outdatedCount > 0 && canRefresh) {
                PrimaryButton(
                    text = pluralStringResource(R.plurals.flashcards_refresh_button, outdatedCount, outdatedCount),
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth()
                )
            }

        }
    }
}

@Composable
internal fun GenerateChoices(
    onGenerateFromStudies: (() -> Unit)?,
    onGenerateFromText: (() -> Unit)?,
    onGenerateExamples: () -> Unit
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = MaterialTheme.spacing.small) {

        if (onGenerateFromStudies != null) {
            GenerateChoice(
                stringResource(R.string.flashcards_generate_from_subject),
                stringResource(R.string.flashcards_generate_from_subject_help),
                onGenerateFromStudies
            )
        }

        if (onGenerateFromText != null) {
            GenerateChoice(
                stringResource(R.string.flashcards_generate_from_text),
                stringResource(R.string.flashcards_generate_from_text_help),
                onGenerateFromText
            )
        }

        // Made on the device from the study descriptions; available without an account or network.
        GenerateChoice(
            stringResource(R.string.flashcards_generate_examples),
            stringResource(R.string.flashcards_generate_examples_help),
            onGenerateExamples
        )

        if (onGenerateFromStudies == null && onGenerateFromText == null) {
            Text(
                stringResource(R.string.flashcards_generate_sign_in),
                modifier = Modifier.padding(MaterialTheme.spacing.medium),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

    }
}

@Composable
private fun GenerateChoice(title: String, help: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
