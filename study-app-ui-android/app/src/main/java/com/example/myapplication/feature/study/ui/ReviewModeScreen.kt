package com.example.myapplication.feature.study.ui

import com.example.myapplication.ui.design.LocalFloatingBarClearance
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.components.SurfaceCard
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.ui.theme.spacing

@Composable
fun ReviewModeScreen(
    subject: String,
    canGenerateFlashcards: Boolean,
    hasSavedFlashcards: Boolean,
    onBack: () -> Unit,
    onStartFlashcards: () -> Unit,
    onStartPomodoro: () -> Unit
) {
    val isDemo = !canGenerateFlashcards && !hasSavedFlashcards
    var showPrivacy by rememberSaveable { mutableStateOf(false) }

    if (showPrivacy) {
        FlashcardPrivacyDialog(
            confirmResource = R.string.flashcards_privacy_close,
            onConfirm = { showPrivacy = false },
            onDismiss = { showPrivacy = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()).padding(bottom = LocalFloatingBarClearance.current)
            .padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.Top
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.back),
                onClick = onBack
            )
            Text(
                text = stringResource(R.string.review_mode_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
        Text(
            text = subject,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.review_mode_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp
        ) {
            Column(modifier = Modifier.padding(MaterialTheme.spacing.large)) {
                Text(
                    text = stringResource(
                        if (isDemo) R.string.flashcards_demo_title else R.string.flashcards_title
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
                Text(
                    text = stringResource(
                        when {
                            isDemo -> R.string.flashcards_demo_description
                            canGenerateFlashcards -> R.string.flashcards_review_description
                            else -> R.string.flashcards_review_saved_description
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (canGenerateFlashcards) {
                    TextButton(
                        onClick = { showPrivacy = true },
                        contentPadding = PaddingValues(vertical = MaterialTheme.spacing.small)
                    ) {
                        Text(stringResource(R.string.flashcards_privacy_link))
                    }
                } else {
                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                }

                PrimaryButton(onClick = onStartFlashcards, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (isDemo) R.string.flashcards_demo_open else R.string.review_with_flashcards))
                }
            }
        }
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp
        ) {
            Column(modifier = Modifier.padding(MaterialTheme.spacing.large)) {
                Text(
                    text = stringResource(R.string.pomodoro_review_option_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
                Text(
                    text = stringResource(R.string.pomodoro_review_option_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                SecondaryButton(
                    onClick = onStartPomodoro,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.review_with_pomodoro))
                }
            }
        }
    }
}
