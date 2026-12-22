package com.example.myapplication.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.feature.study.domain.SpacedRepetitionSchedule

/**
 * Etapas do ciclo de revisão (1, 7, 21 e 60 dias). O documento de design desenha 6,
 * mas a regra de revisão do app continua a mesma.
 */
val REVIEW_STAGES = SpacedRepetitionSchedule.intervalsInDays.size

/**
 * Anel de etapa: o arco em destaque mostra a etapa sobre [total] e o trilho fica
 * em superfície 2. Sem [contentDescription], o anel é decorativo e o texto ao lado
 * precisa dizer a etapa.
 */
@Composable
fun StageRing(
    stage: Int,
    modifier: Modifier = Modifier,
    total: Int = REVIEW_STAGES,
    size: Dp = 28.dp,
    strokeWidth: Dp = 4.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentDescription: String? = null
) {
    val fraction = if (total <= 0) 0f else stage.coerceIn(0, total).toFloat() / total
    val semantics = if (contentDescription == null) {
        Modifier.clearAndSetSemantics {}
    } else {
        Modifier.semantics { this.contentDescription = contentDescription }
    }

    Canvas(modifier.size(size).then(semantics)) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)

        this.drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))

        if (fraction > 0f) {
            this.drawArc(
                color, -90f, fraction * 360f, false, Offset(inset, inset), arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }

    }
}
