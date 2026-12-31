package com.example.myapplication.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class StudyExtraColors(
    val isDark: Boolean,
    val activity: List<Color>,
    val floatingShadow: Color,
    val attention: Color,
    val attentionContainer: Color
) {
    init {
        require(this.activity.size == ActivityLevels) { "A atividade tem $ActivityLevels níveis." }
    }

    fun activityLevel(level: Int): Color = this.activity[level.coerceIn(0, ActivityLevels - 1)]

    companion object {
        const val ActivityLevels = 5
    }
}

internal val LightStudyExtraColors = StudyExtraColors(
    isDark = false,
    activity = SeixoLightActivity,
    floatingShadow = SeixoLightShadow,
    attention = SeixoLightAttention,
    attentionContainer = SeixoLightAttentionContainer
)

internal val DarkStudyExtraColors = StudyExtraColors(
    isDark = true,
    activity = SeixoDarkActivity,
    floatingShadow = SeixoDarkShadow,
    attention = SeixoDarkAttention,
    attentionContainer = SeixoDarkAttentionContainer
)

val LocalStudyExtraColors = staticCompositionLocalOf { LightStudyExtraColors }

val MaterialTheme.studyColors: StudyExtraColors
    @Composable
    @ReadOnlyComposable
    get() = LocalStudyExtraColors.current
