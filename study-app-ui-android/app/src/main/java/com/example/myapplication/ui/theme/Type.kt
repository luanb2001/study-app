package com.example.myapplication.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.myapplication.R

@OptIn(ExperimentalTextApi::class)
private fun manropeFont(weight: FontWeight): Font = Font(
    resId = R.font.manrope,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

val Manrope = FontFamily(
    manropeFont(FontWeight.Medium),
    manropeFont(FontWeight.SemiBold),
    manropeFont(FontWeight.Bold),
    manropeFont(FontWeight.ExtraBold)
)

private fun manrope(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    letterSpacing: TextUnit = 0.sp
) = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing
)

object StudyTextStyles {
    val timer = manrope(92, 100, FontWeight.Bold, (-0.04).em).tabularNumbers

    val screenTitle = manrope(26, 32, FontWeight.ExtraBold, (-0.02).em)

    val greeting = manrope(28, 34, FontWeight.ExtraBold, (-0.02).em)

    val heroTitle = manrope(24, 30, FontWeight.ExtraBold)

    val dialogTitle = manrope(22, 28, FontWeight.ExtraBold, (-0.02).em)

    val subtitle = manrope(20, 26, FontWeight.ExtraBold, (-0.02).em)

    val cardTitle = manrope(17, 24, FontWeight.ExtraBold)

    val body = manrope(15, 22, FontWeight.SemiBold)
    val bodyStrong = manrope(15, 22, FontWeight.Bold)

    val secondary = manrope(13, 18, FontWeight.SemiBold)
    val secondaryLight = manrope(13, 18, FontWeight.Medium)

    val label = manrope(12, 16, FontWeight.Bold)

    val tag = manrope(12, 16, FontWeight.ExtraBold)

    val button = manrope(15, 20, FontWeight.Bold)

    val buttonPrimary = manrope(16, 22, FontWeight.ExtraBold)
}

/*
 * O cronômetro de 92 sp fica só em StudyTextStyles.timer. headlineSmall (título dos
 * diálogos do Material) e titleLarge usam os estilos menores, para que telas antigas e
 * diálogos não fiquem do tamanho do título de tela.
 */
val Typography = Typography(
    displayLarge = StudyTextStyles.greeting,
    displayMedium = StudyTextStyles.greeting,
    displaySmall = StudyTextStyles.screenTitle,
    headlineLarge = StudyTextStyles.greeting,
    headlineMedium = StudyTextStyles.screenTitle,
    headlineSmall = StudyTextStyles.dialogTitle,
    titleLarge = StudyTextStyles.subtitle,
    titleMedium = StudyTextStyles.cardTitle,
    titleSmall = StudyTextStyles.bodyStrong,
    bodyLarge = StudyTextStyles.body,
    bodyMedium = StudyTextStyles.secondary,
    bodySmall = StudyTextStyles.secondaryLight,
    labelLarge = StudyTextStyles.button,
    labelMedium = StudyTextStyles.label,
    labelSmall = manrope(12, 16, FontWeight.SemiBold)
)

val TextStyle.tabularNumbers: TextStyle
    get() = this.copy(fontFeatureSettings = "tnum")
