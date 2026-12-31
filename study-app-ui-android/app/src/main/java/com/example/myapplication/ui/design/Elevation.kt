package com.example.myapplication.ui.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.studyColors

@Composable
fun Modifier.floatingShadow(shape: Shape): Modifier {
    val color = MaterialTheme.studyColors.floatingShadow

    return this.shadow(elevation = 6.dp, shape = shape, clip = false, ambientColor = color, spotColor = color)
}

val FloatingBarClearance = 96.dp

val LocalFloatingBarClearance = compositionLocalOf { 0.dp }

fun Modifier.bleedHorizontal(amount: Dp): Modifier = this.layout { measurable, constraints ->
    val extra = amount.roundToPx() * 2
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = (constraints.minWidth + extra).coerceAtLeast(0),
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth
        )
    )
    this.layout(placeable.width - extra, placeable.height) {
        placeable.place(-amount.roundToPx(), 0)
    }
}

val LocalInsideCard = compositionLocalOf { false }
