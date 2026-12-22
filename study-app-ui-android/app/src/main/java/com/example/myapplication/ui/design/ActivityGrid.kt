package com.example.myapplication.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.studyColors

/**
 * Quadro de atividade: uma coluna por semana, 7 quadrados por coluna, nas 5 cores
 * de atividade. Um nível nulo é um dia fora do período e não é desenhado. O quadro
 * inteiro é lido pela [description].
 */
@Composable
fun ActivityGrid(
    weeks: List<List<Int?>>,
    description: String,
    modifier: Modifier = Modifier,
    cell: Dp = 5.dp,
    gap: Dp = 1.dp
) {
    val extra = MaterialTheme.studyColors
    val width = (cell + gap) * weeks.size - gap
    val height = (cell + gap) * 7 - gap

    Canvas(
        modifier
            .width(width.coerceAtLeast(0.dp))
            .height(height)
            .clearAndSetSemantics { this.contentDescription = description }
    ) {
        val cellPx = cell.toPx()
        val step = cellPx + gap.toPx()
        val radius = CornerRadius(cellPx / 5)

        weeks.forEachIndexed { column, days ->

            days.forEachIndexed { row, level ->

                if (level != null) {
                    this.drawRoundRect(
                        color = extra.activityLevel(level),
                        topLeft = Offset(column * step, row * step),
                        size = Size(cellPx, cellPx),
                        cornerRadius = radius
                    )
                }

            }

        }
    }
}
