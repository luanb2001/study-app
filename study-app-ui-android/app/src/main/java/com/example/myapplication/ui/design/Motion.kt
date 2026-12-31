package com.example.myapplication.ui.design

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

object StudyMotion {
    const val SELECTION_MILLIS = 180

    const val HERO_MILLIS = 500
    val HeroSlide = 6.dp

    val EaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current

    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
