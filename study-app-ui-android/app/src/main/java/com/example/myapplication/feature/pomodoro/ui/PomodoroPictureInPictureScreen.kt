package com.example.myapplication.feature.pomodoro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.tabularNumbers

@Composable
fun PomodoroPictureInPictureScreen(session: PomodoroSessionState?, modifier: Modifier = Modifier) {
    val activeSession = session?.takeIf { it.phase != PomodoroPhase.COMPLETED }
    val remainingSeconds = rememberRemainingSeconds(activeSession)
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeSession?.subject.orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = StudyTextStyles.bodyStrong,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(

                        if (activeSession?.phase == PomodoroPhase.BREAK) {
                            R.string.pomodoro_break
                        } else {
                            R.string.pomodoro_study
                        }

                    ),
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(
                    R.string.pomodoro_time_format,
                    remainingSeconds / 60,
                    remainingSeconds % 60
                ),
                style = StudyTextStyles.screenTitle.tabularNumbers,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}
