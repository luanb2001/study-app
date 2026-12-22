package com.example.myapplication.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.StudyTextStyles

/**
 * Cartão de destaque: cheio de destaque, cantos de 28 dp, texto sobre destaque.
 * Carrega a ação principal da tela, então só existe um por tela. Surge com um leve
 * deslize de 6 dp e esmaecimento; com movimento reduzido, aparece parado.
 */
@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val entrance = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val slide = with(LocalDensity.current) { StudyMotion.HeroSlide.toPx() }

    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(StudyMotion.HERO_MILLIS, easing = StudyMotion.EaseOut))
    }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer {
                    this.alpha = entrance.value
                    this.translationY = (1f - entrance.value) * slide
                }
                .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraLarge)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

/** Ação principal dentro do cartão de destaque: superfície sobre o oliva. */
@Composable
fun HeroPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    PrimaryButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.primary
    ) {
        Text(text, style = StudyTextStyles.buttonPrimary)
    }
}

/** Ação secundária dentro do cartão de destaque: tom suave sobre o oliva. */
@Composable
fun HeroSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    PrimaryButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Text(text, style = StudyTextStyles.button)
    }
}
