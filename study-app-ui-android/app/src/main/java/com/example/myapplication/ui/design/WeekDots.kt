package com.example.myapplication.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.StudyTextStyles

enum class WeekDayState { DONE, TODAY, FUTURE, MISSED }

/** Um dia da semana: a letra que aparece e a descrição lida pelo leitor de tela. */
data class WeekDot(val label: String, val state: WeekDayState, val description: String, val studied: Boolean = false)

/**
 * A semana em 7 círculos de 34 dp: dia feito em tom suave com check, hoje em
 * destaque com anel, futuro (ou passado sem estudo) em superfície 2.
 */
@Composable
fun WeekDots(days: List<WeekDot>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {

        days.forEach { day ->
            Column(
                modifier = Modifier.clearAndSetSemantics { this.contentDescription = day.description },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(day.label, style = StudyTextStyles.label, color = colors.onSurfaceVariant)
                val circle = Modifier.padding(top = 6.dp).size(34.dp)

                when (day.state) {
                    WeekDayState.DONE -> Box(
                        circle.background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = colors.onPrimaryContainer)
                    }
                    WeekDayState.TODAY -> Box(
                        circle
                            .border(2.dp, colors.primary, CircleShape)
                            .padding(4.dp)
                            .background(colors.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {

                        if (day.studied) {
                            Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = colors.onPrimary)
                        }

                    }
                    WeekDayState.FUTURE, WeekDayState.MISSED -> Box(
                        circle.background(colors.surfaceContainerHigh, CircleShape)
                    )
                }

            }
        }

    }
}
