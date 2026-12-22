package com.example.myapplication.ui.design

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Movimento calmo e curto, sempre com função. */
object StudyMotion {
    /** Seleção, troca de aba e chips: muda só cor e fundo. */
    const val SELECTION_MILLIS = 180

    /** Entrada do cartão de destaque. */
    const val HERO_MILLIS = 500
    val HeroSlide = 6.dp

    /** Saída suave (ease-out) exponencial. */
    val EaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
}

/**
 * Se o sistema pediu para remover as animações. Com ela ligada, nada se move:
 * os componentes mostram o estado final direto.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current

    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
