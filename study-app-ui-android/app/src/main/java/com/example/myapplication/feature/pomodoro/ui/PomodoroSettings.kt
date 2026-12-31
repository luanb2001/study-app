package com.example.myapplication.feature.pomodoro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.ui.components.NumberInputField
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing
import com.example.myapplication.ui.theme.tabularNumbers

internal enum class PomodoroSetting { STUDY, BREAK, SESSIONS }

@Composable
internal fun PomodoroSettings(
    locked: Boolean,
    editing: PomodoroSetting?,
    onEdit: (PomodoroSetting) -> Unit,
    studyMinutesText: String,
    breakMinutesText: String,
    sessionCountText: String,
    validStudyMinutes: Int?,
    validBreakMinutes: Int?,
    validSessionCount: Int?,
    exceedsCycleLimit: Boolean,
    durationValidationMessage: String,
    onStudyMinutesChange: (String) -> Unit,
    onBreakMinutesChange: (String) -> Unit,
    onSessionCountChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.configuration),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
            style = StudyTextStyles.label,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (exceedsCycleLimit && !locked) {
            Text(
                text = stringResource(R.string.pomodoro_total_limit, MAX_TIMER_MINUTES),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                style = StudyTextStyles.secondary,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingChip(
                label = stringResource(R.string.study_duration_short),
                value = studyMinutesText,
                invalid = validStudyMinutes == null,
                selected = editing == PomodoroSetting.STUDY,
                enabled = !locked,
                onClick = { onEdit(PomodoroSetting.STUDY) }
            )
            SettingChip(
                label = stringResource(R.string.break_duration_short),
                value = breakMinutesText,
                invalid = validBreakMinutes == null,
                selected = editing == PomodoroSetting.BREAK,
                enabled = !locked,
                onClick = { onEdit(PomodoroSetting.BREAK) }
            )
            SettingChip(
                label = stringResource(R.string.number_of_sessions),
                value = sessionCountText,
                invalid = validSessionCount == null,
                selected = editing == PomodoroSetting.SESSIONS,
                enabled = !locked,
                onClick = { onEdit(PomodoroSetting.SESSIONS) }
            )
        }

        when (editing) {
            PomodoroSetting.STUDY -> NumberInputField(
                label = stringResource(R.string.study_duration_short),
                value = studyMinutesText,
                onValueChange = onStudyMinutesChange,
                isError = validStudyMinutes == null,
                supportingText = durationValidationMessage.takeIf { validStudyMinutes == null },
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium)
            )
            PomodoroSetting.BREAK -> NumberInputField(
                label = stringResource(R.string.break_duration_short),
                value = breakMinutesText,
                onValueChange = onBreakMinutesChange,
                isError = validBreakMinutes == null,
                supportingText = durationValidationMessage.takeIf { validBreakMinutes == null },
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium)
            )
            PomodoroSetting.SESSIONS -> NumberInputField(
                label = stringResource(R.string.number_of_sessions),
                value = sessionCountText,
                onValueChange = onSessionCountChange,
                isError = validSessionCount == null,
                supportingText = stringResource(R.string.pomodoro_sessions_validation).takeIf { validSessionCount == null },
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium)
            )
            null -> Unit
        }

    }
}

@Composable
private fun SettingChip(
    label: String,
    value: String,
    invalid: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val container = when {
        selected -> colors.onBackground
        invalid -> colors.errorContainer
        else -> colors.surfaceContainer
    }
    val content = when {
        selected -> colors.background
        invalid -> colors.error
        else -> colors.onSurface
    }

    Surface(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.alpha(if (enabled) 1f else 0.6f).semantics { contentDescription = "$label: $value" },
        shape = CircleShape,
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            if (!enabled) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            }

            Text(label, style = StudyTextStyles.secondary)
            Spacer(Modifier.width(6.dp))
            Text(value.ifEmpty { "–" }, style = StudyTextStyles.label.tabularNumbers)
        }
    }
}
