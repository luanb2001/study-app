package com.example.myapplication.feature.pomodoro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.R
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.ui.design.DueTag
import com.example.myapplication.ui.design.DueTagKind
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing
import com.example.myapplication.ui.theme.tabularNumbers

private const val LONG_TIMER_SECONDS = 100 * 60

@Composable
private fun SessionDots(current: Int, total: Int) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        for (index in 1..total.coerceAtMost(MAX_SESSION_DOTS)) {
            val dot = Modifier.size(if (index == current) 14.dp else 10.dp)

            when {
                index < current -> Box(dot.background(colors.primary, CircleShape))
                index == current -> Box(dot.border(3.dp, colors.primary, CircleShape))
                else -> Box(dot.background(colors.outlineVariant, CircleShape))
            }

        }

    }
}

private const val MAX_SESSION_DOTS = 12

@Composable
internal fun PomodoroCountdown(
    phase: PomodoroPhase,
    remainingSeconds: Int,
    phaseDuration: Int,
    currentSession: Int,
    sessionCount: Int
) {
    DueTag(
        text = stringResource(if (phase == PomodoroPhase.BREAK) R.string.pomodoro_break else R.string.pomodoro_study),
        kind = if (phase == PomodoroPhase.BREAK) DueTagKind.NEUTRAL else DueTagKind.TODAY
    )

    Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

    Text(
        text = stringResource(R.string.pomodoro_time_format, remainingSeconds / 60, remainingSeconds % 60),
        style = if (remainingSeconds >= LONG_TIMER_SECONDS) {
            StudyTextStyles.timer.copy(fontSize = 72.sp, lineHeight = 80.sp)
        } else {
            StudyTextStyles.timer
        },
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1
    )
    Text(
        text = stringResource(R.string.pomodoro_time_total, phaseDuration / 60, 0),
        style = StudyTextStyles.secondary.tabularNumbers,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))
    SessionDots(currentSession, sessionCount)
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
    Text(
        text = stringResource(R.string.pomodoro_session_count, currentSession, sessionCount),
        style = StudyTextStyles.secondary.tabularNumbers,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun PomodoroControls(
    isRunning: Boolean,
    hasSession: Boolean,
    enabled: Boolean,
    onReset: () -> Unit,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundIconButton(
                    icon = Icons.Outlined.RestartAlt,
                    contentDescription = stringResource(R.string.reset),
                    onClick = onReset,
                    size = 56.dp
                )
                Text(
                    stringResource(R.string.reset),
                    modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics {},
                    style = StudyTextStyles.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        RoundIconButton(
            icon = if (isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
            contentDescription = stringResource(
                when {
                    isRunning -> R.string.pause
                    hasSession -> R.string.resume_study
                    else -> R.string.start
                }
            ),
            onClick = onToggle,
            enabled = enabled,
            size = 84.dp,
            iconSize = 36.dp,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
        Spacer(Modifier.weight(1f))
        // Keeps the play button centred between the two sides.
        Spacer(Modifier.size(56.dp))
    }
}

@Composable
internal fun PomodoroNextPhase(phase: PomodoroPhase, studyMinutes: Int, breakMinutes: Int) {
    val nextPhase = if (phase == PomodoroPhase.STUDY) R.string.pomodoro_break else R.string.pomodoro_study
    val nextDuration = if (phase == PomodoroPhase.STUDY) breakMinutes else studyMinutes

    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.SkipNext,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
        Text(
            text = stringResource(R.string.pomodoro_next_phase, stringResource(nextPhase), nextDuration),
            style = StudyTextStyles.secondary.tabularNumbers,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
