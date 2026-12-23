package com.example.myapplication.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.studyColors

enum class DueTagKind { TODAY, OVERDUE, NEUTRAL, ATTENTION }

/**
 * Etiqueta em pílula pequena: "hoje" em tom suave, "atrasada" no fundo de atrasada.
 * O texto sempre aparece escrito, porque a cor nunca é o único sinal.
 */
@Composable
fun DueTag(text: String, kind: DueTagKind, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (kind) {
        DueTagKind.TODAY -> colors.primaryContainer to colors.onPrimaryContainer
        DueTagKind.OVERDUE -> colors.errorContainer to colors.error
        DueTagKind.NEUTRAL -> colors.surfaceContainerHigh to colors.onSurfaceVariant
        DueTagKind.ATTENTION -> MaterialTheme.studyColors.attentionContainer to MaterialTheme.studyColors.attention
    }

    Text(
        text = text,
        modifier = modifier
            .background(container, CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        style = StudyTextStyles.tag,
        color = content,
        maxLines = 1
    )
}
