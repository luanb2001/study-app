package com.example.myapplication

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.myapplication.ui.theme.DarkStudyExtraColors
import com.example.myapplication.ui.theme.LightStudyExtraColors
import com.example.myapplication.ui.theme.StudyDarkColorScheme
import com.example.myapplication.ui.theme.StudyLightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Confere o tema contra a tabela de cores e de contraste do design system Seixo. */
class StudyThemeColorsTest {

    @Test
    fun lightSchemeUsesTheDocumentedRoles() {
        val scheme = StudyLightColorScheme

        assertEquals(Color(0xFFECECE5), scheme.background)
        assertEquals(Color(0xFFF8F8F3), scheme.surfaceContainer)
        assertEquals(Color(0xFFEFEFE8), scheme.surfaceContainerHigh)
        assertEquals(Color(0xFF22241A), scheme.onSurface)
        assertEquals(Color(0xFF5B5E4D), scheme.onSurfaceVariant)
        assertEquals(Color(0xFFDCDCD2), scheme.outlineVariant)
        assertEquals(Color(0xFF5E6A2E), scheme.primary)
        assertEquals(Color(0xFFE4E7D2), scheme.primaryContainer)
        assertEquals(Color(0xFF2A300F), scheme.onPrimaryContainer)
        assertEquals(Color(0xFFB23A2E), scheme.error)
        assertEquals(Color(0xFFF8E1DD), scheme.errorContainer)
    }

    @Test
    fun darkSchemeUsesTheDocumentedRoles() {
        val scheme = StudyDarkColorScheme

        assertEquals(Color(0xFF121310), scheme.background)
        assertEquals(Color(0xFF1C1D18), scheme.surfaceContainer)
        assertEquals(Color(0xFFCBD58F), scheme.primary)
        assertEquals(Color(0xFF2A300F), scheme.onPrimary)
        assertEquals(Color(0xFFF2A497), scheme.error)
    }

    @Test
    fun lightThemeHasNoPureWhiteExceptOnAccent() {
        val white = Color.White
        val scheme = StudyLightColorScheme
        val roles = listOf(
            scheme.background, scheme.surface, scheme.surfaceBright, scheme.surfaceContainerLowest,
            scheme.surfaceContainerLow, scheme.surfaceContainer, scheme.surfaceContainerHigh,
            scheme.surfaceContainerHighest, scheme.surfaceVariant, scheme.primaryContainer,
            scheme.secondaryContainer, scheme.errorContainer, scheme.onError, scheme.inverseOnSurface
        )

        roles.forEach { assertNotEquals(white, it) }

        assertEquals(white, scheme.onPrimary)
    }

    @Test
    fun textPairsMeetWcagAaInBothThemes() {
        listOf(StudyLightColorScheme, StudyDarkColorScheme).forEach { scheme ->
            textPairs(scheme).forEach { (name, pair) ->
                val ratio = contrast(pair.first, pair.second)

                assertTrue("$name tem $ratio:1", ratio >= 4.5)
            }
        }
    }

    @Test
    fun activityHasFiveLevelsAndClampsOutOfRange() {
        listOf(LightStudyExtraColors, DarkStudyExtraColors).forEach { colors ->
            assertEquals(5, colors.activity.size)
            assertEquals(colors.activity.first(), colors.activityLevel(-1))
            assertEquals(colors.activity.last(), colors.activityLevel(9))
        }

        assertEquals(StudyLightColorScheme.primary, LightStudyExtraColors.activity.last())
        assertEquals(StudyDarkColorScheme.primary, DarkStudyExtraColors.activity.last())
    }

    private fun textPairs(scheme: ColorScheme): List<Pair<String, Pair<Color, Color>>> = listOf(
        "texto sobre fundo" to (scheme.onBackground to scheme.background),
        "texto 2 sobre fundo" to (scheme.onSurfaceVariant to scheme.background),
        "texto 2 sobre superfície" to (scheme.onSurfaceVariant to scheme.surfaceContainer),
        "destaque sobre superfície" to (scheme.primary to scheme.surfaceContainer),
        "sobre destaque" to (scheme.onPrimary to scheme.primary),
        "sobre tom suave" to (scheme.onPrimaryContainer to scheme.primaryContainer),
        "atrasada sobre fundo de atrasada" to (scheme.error to scheme.errorContainer),
        "atrasada sobre superfície" to (scheme.error to scheme.surfaceContainer)
    )

    @Test
    fun eachActivityLevelStandsOutFromTheOneBelowInBothThemes() {

        for (extra in listOf(LightStudyExtraColors, DarkStudyExtraColors)) {

            for (level in 1 until extra.activity.size) {
                val ratio = this.contrast(extra.activityLevel(level), extra.activityLevel(level - 1))
                // A day with one session was once almost the colour of an empty day (1.01).
                assertTrue("Nível $level: contraste $ratio", ratio >= 1.25)
            }

        }
    }

    private fun contrast(foreground: Color, background: Color): Double {
        val lighter = maxOf(foreground.luminance(), background.luminance()) + 0.05
        val darker = minOf(foreground.luminance(), background.luminance()) + 0.05

        return lighter.toDouble() / darker
    }
}
