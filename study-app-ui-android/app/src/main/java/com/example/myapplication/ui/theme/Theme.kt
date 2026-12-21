package com.example.myapplication.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val LightColorScheme = lightColorScheme(
    primary = LightAction,
    onPrimary = LightSurface,
    primaryContainer = LightTonal,
    onPrimaryContainer = LightText,
    secondary = LightMutedText,
    onSecondary = LightSurface,
    secondaryContainer = LightTonal,
    onSecondaryContainer = LightText,
    tertiary = LightOverdue,
    onTertiary = LightSurface,
    tertiaryContainer = LightOverdueContainer,
    onTertiaryContainer = LightOnOverdueContainer,

    background = LightBackground,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightTonal,
    onSurfaceVariant = LightMutedText,
    surfaceBright = LightSurface,
    surfaceDim = LightLine,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightBackground,
    surfaceContainerHigh = LightBackground,
    surfaceContainerHighest = LightTonal,
    outline = LightOutline,
    outlineVariant = LightLine,
    surfaceTint = LightAction,
    inversePrimary = DarkAction,
    inverseSurface = LightAction,
    inverseOnSurface = LightBackground
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAction,
    onPrimary = DarkOnAction,
    primaryContainer = DarkTonal,
    onPrimaryContainer = DarkText,
    secondary = DarkMutedText,
    onSecondary = DarkOnAction,
    secondaryContainer = DarkTonal,
    onSecondaryContainer = DarkText,
    tertiary = DarkOverdue,
    onTertiary = DarkOnAction,
    tertiaryContainer = DarkOverdueContainer,
    onTertiaryContainer = DarkOnOverdueContainer,

    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkTonal,
    onSurfaceVariant = DarkMutedText,
    surfaceBright = DarkLine,
    surfaceDim = DarkBackground,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkTonal,
    surfaceContainerHighest = DarkTonal,
    outline = DarkOutline,
    outlineVariant = DarkLine,
    surfaceTint = DarkAction,
    inversePrimary = LightAction,
    inverseSurface = DarkText,
    inverseOnSurface = DarkBackground
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Travado em false para garantir a identidade visual única do aplicativo
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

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

    CompositionLocalProvider(LocalBookshelfColors provides if (darkTheme) DarkBookshelf else LightBookshelf) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes
        ) {
            // Screens drawn outside a Surface, such as the login, would otherwise get black text in the dark theme.
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                LocalSpacing provides Spacing(),
                content = content
            )
        }
    }
}
