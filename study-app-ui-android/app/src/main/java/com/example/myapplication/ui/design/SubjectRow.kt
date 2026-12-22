package com.example.myapplication.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.tabularNumbers

/**
 * Linha de assunto: anel de etapa, nome, etiqueta opcional e tempo. Selecionada,
 * ganha fundo em tom suave e nome em peso 800. [description] é o que o leitor de
 * tela anuncia pela linha inteira.
 */
@Composable
fun SubjectRow(
    name: String,
    time: String?,
    stage: Int?,
    description: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    supportingColor: Color = Color.Unspecified,
    tag: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    selected: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        if (selected) colors.primaryContainer else Color.Transparent,
        tween(StudyMotion.SELECTION_MILLIS),
        label = "subjectRowBackground"
    )
    val clickable = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(enabled = enabled, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 48.dp else 56.dp)
            .background(background, MaterialTheme.shapes.small)
            .then(clickable)
            .clearAndSetSemantics {
                this.contentDescription = description
                this.selected = selected
                if (onClick != null) this.role = Role.Button
                if (onClick != null && !enabled) this.disabled()
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        if (stage != null) {
            StageRing(stage = stage, size = 24.dp, strokeWidth = 3.5.dp)
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = if (selected) StudyTextStyles.body.copy(fontWeight = FontWeight.ExtraBold) else StudyTextStyles.body,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (supporting != null) {
                Text(
                    text = supporting,
                    style = StudyTextStyles.secondary,
                    color = supportingColor.takeOrElse { colors.onSurfaceVariant }
                )
            }

        }

        tag?.invoke()

        if (time != null) Text(
            text = time,
            style = StudyTextStyles.secondary.tabularNumbers,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}
