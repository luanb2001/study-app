package com.example.myapplication.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.tabularNumbers

enum class CalendarDayState { NORMAL, TODAY, OUTSIDE_MONTH }

/**
 * Dia do calendário: círculo de 40 dp com até 3 pontos de 4 dp embaixo do número.
 * Hoje fica em tom suave; selecionado, em destaque. A área de toque tem 48 dp.
 */
@Composable
fun CalendarDay(
    day: String,
    state: CalendarDayState,
    selected: Boolean,
    markers: List<Color>,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        when {
            selected -> colors.primary
            state == CalendarDayState.TODAY -> colors.primaryContainer
            else -> Color.Transparent
        },
        tween(StudyMotion.SELECTION_MILLIS),
        label = "calendarDayContainer"
    )
    val content = when {
        selected -> colors.onPrimary
        state == CalendarDayState.TODAY -> colors.onPrimaryContainer
        state == CalendarDayState.OUTSIDE_MONTH -> colors.onSurfaceVariant.copy(alpha = 0.55f)
        else -> colors.onSurface
    }

    Box(
        modifier = modifier
            // In a 7-column month the width comes from the row; the height keeps the 48 dp target.
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                this.contentDescription = description
                this.selected = selected
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.size(40.dp).background(container, CircleShape),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = day,
                style = StudyTextStyles.body.copy(
                    fontWeight = if (selected || state == CalendarDayState.TODAY) FontWeight.ExtraBold else FontWeight.SemiBold
                ).tabularNumbers,
                color = content
            )
            Row(Modifier.height(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {

                markers.take(3).forEach { marker ->
                    Box(Modifier.size(4.dp).background(if (selected) colors.onPrimary else marker, CircleShape))
                }

            }
        }
    }
}
