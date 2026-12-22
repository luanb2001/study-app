package com.example.myapplication.feature.study.ui

import com.example.myapplication.ui.design.LocalFloatingBarClearance
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.components.SurfaceCard
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.ui.components.keepVisibleWhileTyping
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import com.example.myapplication.feature.study.domain.model.fitsStudyDuration
import com.example.myapplication.ui.components.NumberInputField
import com.example.myapplication.ui.theme.spacing

private data class StudyConfiguration(
    val subject: String,
    val studyMinutes: Int,
    val breakMinutes: Int,
    val sessions: Int
)

@Composable
fun StartStudyScreen(
    modifier: Modifier = Modifier,
    onStartStudy: (
        subject: String,
        durationMinutes: Int,
        breakMinutes: Int,
        sessions: Int
    ) -> Unit = { _, _, _, _ -> },
    onBack: () -> Unit = {},
    initialSubject: String = "",
    canStartStudy: Boolean = true
) {
    var subject by rememberSaveable {
        mutableStateOf(initialSubject)
    }

    var duration by rememberSaveable { mutableStateOf("25") }
    var breakDuration by rememberSaveable { mutableStateOf("5") }
    var sessionCount by rememberSaveable { mutableStateOf("4") }
    val durationMinutes = duration.toIntOrNull()
    val breakDurationMinutes = breakDuration.toIntOrNull()
    val sessions = sessionCount.toIntOrNull()
    val exceedsTotal = durationMinutes != null && sessions != null &&
        durationMinutes.toLong() * sessions > MAX_TIMER_MINUTES
    val configuration = when {
        !isValidStudySubject(subject.trim()) -> null
        durationMinutes == null || durationMinutes !in 1..MAX_TIMER_MINUTES -> null
        breakDurationMinutes == null || breakDurationMinutes !in 1..MAX_TIMER_MINUTES -> null
        sessions == null || !fitsStudyDuration(durationMinutes, sessions) -> null
        else -> StudyConfiguration(
            subject = subject.trim(),
            studyMinutes = durationMinutes,
            breakMinutes = breakDurationMinutes,
            sessions = sessions
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()).padding(bottom = LocalFloatingBarClearance.current)
            .padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.Top
    ) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RoundIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.back),
                onClick = onBack
            )

            Text(
                text = stringResource(R.string.start_study_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))

        Text(
            text = stringResource(R.string.start_study_subtitle),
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
                    text = stringResource(R.string.study_prompt),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
                StudyTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = null,
                    isError = subject.trim().length > MAX_SUBJECT_LENGTH,
                    supportingText = (stringResource(R.string.study_subject_limit, MAX_SUBJECT_LENGTH)).takeIf { subject.trim().length > MAX_SUBJECT_LENGTH },
                    modifier = Modifier.fillMaxWidth(),
                    fieldModifier = Modifier.keepVisibleWhileTyping(),
                    placeholder = stringResource(R.string.subject_example),
                    singleLine = true
                )
            }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp
        ) {
            Column(modifier = Modifier.padding(MaterialTheme.spacing.large)) {
                Text(
                    text = stringResource(R.string.configuration),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                ) {
                    NumberInputField(
                        label = stringResource(R.string.study_duration_short),
                        value = duration,
                        onValueChange = { duration = it },
                        modifier = Modifier.weight(1f)
                    )
                    NumberInputField(
                        label = stringResource(R.string.break_duration_short),
                        value = breakDuration,
                        onValueChange = { breakDuration = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                NumberInputField(
                    label = stringResource(R.string.number_of_sessions),
                    value = sessionCount,
                    onValueChange = { sessionCount = it },
                    isError = exceedsTotal,
                    supportingText = stringResource(R.string.pomodoro_total_limit, MAX_TIMER_MINUTES)
                        .takeIf { exceedsTotal },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        PrimaryButton(
            onClick = {
                configuration?.let {
                    onStartStudy(
                        it.subject,
                        it.studyMinutes,
                        it.breakMinutes,
                        it.sessions
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = configuration != null && canStartStudy
        ) {
            Text(stringResource(R.string.start_study))
        }
    }
}
