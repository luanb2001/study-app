package com.example.myapplication.ui.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.studyColors

/**
 * Sombra de quem flutua sobre o conteúdo: a barra de navegação, o detalhe da estante
 * e o botão Agendar. Todo o resto do app é plano.
 */
@Composable
fun Modifier.floatingShadow(shape: Shape): Modifier {
    val color = MaterialTheme.studyColors.floatingShadow

    return this.shadow(elevation = 6.dp, shape = shape, clip = false, ambientColor = color, spotColor = color)
}

/** Espaço livre no fim do conteúdo, para a barra flutuante não cobrir o último item. */
val FloatingBarClearance = 96.dp

/**
 * Espaço que o conteúdo deixa no fim para a barra flutuante: [FloatingBarClearance]
 * quando a barra aparece, zero quando ela some (revisão de flashcards, picture-in-picture).
 */
val LocalFloatingBarClearance = compositionLocalOf { 0.dp }

/**
 * Estende o elemento [amount] para cada lado, além do espaço interno do pai. Usado
 * por linhas selecionáveis dentro de cartão, para o texto alinhar com o título.
 */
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

/**
 * True inside a raised card ([com.example.myapplication.ui.components.SurfaceCard]), which has the same fill as
 * fields and secondary buttons. They then use a tone that stands out from the card.
 */
val LocalInsideCard = compositionLocalOf { false }
