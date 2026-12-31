package com.example.myapplication.feature.pomodoro.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.model.MAX_DESCRIPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.ui.components.LocalSaveAction
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.keepVisibleWhileTyping
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing

@Composable
internal fun PomodoroCompletionCard(
    completedStudyMinutes: Int,
    summary: String,
    studyFinalized: Boolean,
    saveAction: LocalSaveAction,
    canFinish: Boolean,
    canAddSessions: Boolean,
    summaryValid: Boolean,
    onSummaryChange: (String) -> Unit,
    onAddMoreSessions: () -> Unit
) {
    SurfaceCard {
        Text(
            text = stringResource(R.string.study_finished),
            modifier = Modifier.semantics { heading() },
            style = StudyTextStyles.heroTitle,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
        Text(
            text = stringResource(R.string.study_finished_duration, completedStudyMinutes),
            style = StudyTextStyles.body,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        StudyTextField(
            value = summary,
            enabled = !saveAction.saving,
            isError = !summaryValid,
            supportingText = stringResource(R.string.study_description_limit, MAX_DESCRIPTION_LENGTH)
                .takeIf { !summaryValid },
            onValueChange = onSummaryChange,
            label = stringResource(R.string.study_summary),
            placeholder = stringResource(R.string.study_summary_hint),
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
            fieldModifier = Modifier.keepVisibleWhileTyping()
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        LocalSaveFeedback(saveAction, R.string.pomodoro_save_failed)
        PrimaryButton(
            text = stringResource(
                if (saveAction.saving) {
                    R.string.register_study_saving
                } else if (studyFinalized) {
                    R.string.study_finalized
                } else {
                    R.string.finish_study
                }
            ),
            onClick = saveAction::submit,
            enabled = !studyFinalized && canFinish && !saveAction.saving,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
        SecondaryButton(
            text = stringResource(R.string.add_more_sessions),
            onClick = onAddMoreSessions,
            enabled = canAddSessions && !saveAction.saving,
            onCard = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (!canAddSessions) {
            Text(
                text = stringResource(R.string.pomodoro_total_limit, MAX_TIMER_MINUTES),
                modifier = Modifier.padding(top = MaterialTheme.spacing.small),
                style = StudyTextStyles.secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

    }
}
