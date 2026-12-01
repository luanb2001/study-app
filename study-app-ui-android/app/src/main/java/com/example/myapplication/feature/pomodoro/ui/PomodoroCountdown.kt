package com.example.myapplication.feature.pomodoro.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import kotlinx.coroutines.delay

@Composable
internal fun rememberRemainingSeconds(session: PomodoroSessionState?, idleSeconds: Int = 0): Int {
    var seconds by remember(session, idleSeconds) {
        mutableIntStateOf(session?.currentRemainingSeconds() ?: idleSeconds)
    }
    LaunchedEffect(session, idleSeconds) {

        if (session?.isRunning != true) return@LaunchedEffect

        while (seconds > 0) {
            delay(250L)
            seconds = session.currentRemainingSeconds()
        }

    }
    return seconds
}
