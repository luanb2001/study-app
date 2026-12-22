package com.example.myapplication.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/**
 * Formas do design system. Botões, chips, barra de navegação e etiquetas usam
 * CircleShape (pílula); botões só de ícone e dias do calendário, círculo.
 */
internal val StudyShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp), // menus e dicas do Material
    small = RoundedCornerShape(16.dp),      // linhas selecionáveis dentro de cartão
    medium = RoundedCornerShape(20.dp),     // itens em cartão, campos
    large = RoundedCornerShape(24.dp),      // cartões comuns
    extraLarge = RoundedCornerShape(28.dp)  // cartão de destaque, painel de Entrar, detalhe flutuante
)

/** Campo de texto: cantos de 18 dp, entre medium e small. */
val StudyFieldShape = RoundedCornerShape(18.dp)

internal val StudyLightColorScheme = studyColorScheme(
    dark = false,
    background = SeixoLightBackground,
    surface = SeixoLightSurface,
    surface2 = SeixoLightSurface2,
    text = SeixoLightText,
    text2 = SeixoLightText2,
    line = SeixoLightLine,
    accent = SeixoLightAccent,
    onAccent = SeixoLightOnAccent,
    soft = SeixoLightSoft,
    onSoft = SeixoLightOnSoft,
    overdue = SeixoLightOverdue,
    overdueContainer = SeixoLightOverdueContainer,
    inverseAccent = SeixoDarkAccent
)

internal val StudyDarkColorScheme = studyColorScheme(
    dark = true,
    background = SeixoDarkBackground,
    surface = SeixoDarkSurface,
    surface2 = SeixoDarkSurface2,
    text = SeixoDarkText,
    text2 = SeixoDarkText2,
    line = SeixoDarkLine,
    accent = SeixoDarkAccent,
    onAccent = SeixoDarkOnAccent,
    soft = SeixoDarkSoft,
    onSoft = SeixoDarkOnSoft,
    overdue = SeixoDarkOverdue,
    overdueContainer = SeixoDarkOverdueContainer,
    inverseAccent = SeixoLightAccent
)

/**
 * Liga os 13 papéis do design system aos papéis do Material 3, conforme a tabela
 * "Cores no esquema do Material 3". Os papéis que o documento não cita (secondary,
 * tertiary, inverse e os extremos de surfaceContainer) recebem a cor do papel mais
 * próximo, para que nenhum componente do Material saia com cor fora da paleta.
 */
@Suppress("LongParameterList")
private fun studyColorScheme(
    dark: Boolean,
    background: Color,
    surface: Color,
    surface2: Color,
    text: Color,
    text2: Color,
    line: Color,
    accent: Color,
    onAccent: Color,
    soft: Color,
    onSoft: Color,
    overdue: Color,
    overdueContainer: Color,
    inverseAccent: Color
): ColorScheme {
    // Todos os papéis são dados aqui, então o construtor claro serve aos dois temas.
    return lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = soft,
        onPrimaryContainer = onSoft,
        inversePrimary = inverseAccent,
        secondary = text2,
        onSecondary = surface,
        secondaryContainer = soft,
        onSecondaryContainer = onSoft,
        // As telas ainda não refeitas marcam “atrasada” em tertiary.
        tertiary = overdue,
        onTertiary = overdueContainer,
        tertiaryContainer = overdueContainer,
        onTertiaryContainer = overdue,
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = surface2,
        onSurfaceVariant = text2,
        // Sem tinta: cartões se separam do fundo só pelo tom, nunca pela elevação.
        surfaceTint = Color.Transparent,
        inverseSurface = text,
        inverseOnSurface = background,
        error = overdue,
        onError = overdueContainer,
        errorContainer = overdueContainer,
        onErrorContainer = overdue,
        outline = text2,
        outlineVariant = line,
        scrim = Color.Black.copy(alpha = if (dark) 0.6f else 0.32f),
        surfaceBright = surface,
        surfaceDim = background,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface2,
        surfaceContainerHighest = surface2
    )
}

/**
 * Tema do Study App (direção Seixo em oliva), montado sobre o MaterialTheme.
 * Sem cores dinâmicas do papel de parede: elas trocariam o oliva.
 */
@Composable
fun StudyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudyDarkColorScheme else StudyLightColorScheme
    val extraColors = if (darkTheme) DarkStudyExtraColors else LightStudyExtraColors

    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window

            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalStudyExtraColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = StudyShapes
        ) {
            // Telas desenhadas fora de uma Surface, como Entrar, ficariam com texto preto no tema escuro.
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                LocalSpacing provides Spacing(),
                content = content
            )
        }
    }
}
