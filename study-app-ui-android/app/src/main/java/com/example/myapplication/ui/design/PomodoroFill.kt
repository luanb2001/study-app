package com.example.myapplication.ui.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Preenchimento do Pomodoro: [level] vai de 0 (vazio) a 1 (cheio) e sobe de baixo
 * para cima, de forma contínua e linear, a cada segundo. No intervalo o nível desce.
 * Com movimento reduzido, mostra o nível parado e só o número muda.
 */
@Composable
fun PomodoroFill(
    level: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val shown by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else tween(FILL_STEP_MILLIS, easing = LinearEasing),
        label = "pomodoroFill"
    )

    Box(modifier) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(shown)
                .background(color)
        )
        content()
    }
}

private const val FILL_STEP_MILLIS = 1_000
