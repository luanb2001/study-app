package com.example.myapplication.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Cores do design system que não têm papel no ColorScheme do Material 3.
 *
 * Os demais papéis ficam no ColorScheme: fundo em background, superfície em
 * surfaceContainer, superfície 2 em surfaceContainerHigh, destaque em primary,
 * tom suave em primaryContainer e atrasada em error.
 */
@Immutable
data class StudyExtraColors(
    /** Se o tema aplicado é o escuro, que pode diferir do sistema pela escolha no app. */
    val isDark: Boolean,
    /** Quadro de atividade do Perfil, do nível 0 (sem estudo) ao 4. Sempre 5 cores. */
    val activity: List<Color>,
    /** Cor da sombra de quem flutua sobre o conteúdo; use em spotColor e ambientColor. */
    val floatingShadow: Color,
    /** Algo que pede atenção sem ser erro, como cartões de uma página do Notion que mudou. */
    val attention: Color,
    val attentionContainer: Color
) {
    init {
        require(this.activity.size == ActivityLevels) { "A atividade tem $ActivityLevels níveis." }
    }

    /** Cor do nível de atividade, limitado entre 0 e 4. */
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
