package com.example.myapplication.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.StudyTextStyles

/**
 * Chip de filtro em pílula de 36 dp (a área de toque continua com 48 dp).
 * Selecionado: fundo na cor texto e letra na cor fundo. Normal: superfície.
 */
@Composable
fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) colors.onBackground else colors.surfaceContainer,
        tween(StudyMotion.SELECTION_MILLIS),
        label = "filterPillContainer"
    )
    val content by animateColorAsState(
        if (selected) colors.background else colors.onSurface,
        tween(StudyMotion.SELECTION_MILLIS),
        label = "filterPillContent"
    )

    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.heightIn(min = 36.dp),
        enabled = enabled,
        shape = CircleShape,
        color = container,
        contentColor = content
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(text, style = StudyTextStyles.label, maxLines = 1)
        }
    }
}
