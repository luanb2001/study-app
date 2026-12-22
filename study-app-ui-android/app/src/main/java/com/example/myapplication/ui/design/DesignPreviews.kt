package com.example.myapplication.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.StudyTheme

/* Amostras dos componentes próprios, nos temas claro e escuro. Só para preview. */

@Composable
private fun ComponentsSample() {
    val colors = MaterialTheme.colorScheme

    Column(
        Modifier.background(colors.background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HeroCard {
            Text("Próxima revisão · etapa 3 de 6", style = StudyTextStyles.secondary)
            Text("Funções do 2º grau", style = StudyTextStyles.heroTitle)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroPrimaryButton("Revisar", onClick = {})
                HeroSecondaryButton("Estudo livre", onClick = {})
            }
        }

        Column(
            Modifier.fillMaxWidth().background(colors.surfaceContainer, MaterialTheme.shapes.large).padding(8.dp)
        ) {
            SubjectRow(
                name = "Revolução Francesa", time = "1 h 40 min", stage = 3, description = "",
                tag = { DueTag("atrasada", DueTagKind.OVERDUE) }, onClick = {}
            )
            SubjectRow(
                name = "Geografia", time = "50 min", stage = 5, description = "",
                tag = { DueTag("hoje", DueTagKind.TODAY) }, selected = true, onClick = {}
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Tudo", selected = true, onClick = {})
            FilterPill("3 meses", selected = false, onClick = {})
            FilterPill("Semana", selected = false, onClick = {})
        }

        WeekDots(
            listOf("S", "T", "Q", "Q", "S", "S", "D").mapIndexed { index, label ->
                WeekDot(
                    label,
                    when {
                        index < 3 -> WeekDayState.DONE
                        index == 3 -> WeekDayState.TODAY
                        else -> WeekDayState.FUTURE
                    },
                    label
                )
            }
        )

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CalendarDay("20", CalendarDayState.NORMAL, false, listOf(colors.primary), "", {})
            CalendarDay("21", CalendarDayState.TODAY, false, listOf(colors.primary, colors.error), "", {})
            CalendarDay("22", CalendarDayState.NORMAL, true, listOf(colors.onSurfaceVariant), "", {})
            RoundIconButton(Icons.Outlined.Pause, "Pausar", onClick = {})
            StageRing(stage = 4)
        }

        ActivityGrid(
            weeks = List(30) { week -> List(7) { day -> (week * 7 + day) % 5 } },
            description = ""
        )

        StudyTextField(value = "ana@exemplo.com", onValueChange = {}, label = "E-mail", modifier = Modifier.fillMaxWidth())
        PrimaryButton("Entrar", onClick = {}, modifier = Modifier.fillMaxWidth())
        SecondaryButton("Criar conta", onClick = {}, modifier = Modifier.fillMaxWidth())

        PomodoroFill(level = 0.6f, modifier = Modifier.fillMaxWidth().height(80.dp)) {
            Text("14:32", modifier = Modifier.align(Alignment.Center), style = StudyTextStyles.screenTitle)
        }

        Box {
            FloatingDetail {
                Text("Redes", style = StudyTextStyles.cardTitle)
                Text("1 h 40 min · etapa 2 de 6", style = StudyTextStyles.secondary)
            }
        }

        FloatingNavBar(
            items = listOf(
                FloatingNavItem("home", "Início", Icons.Outlined.Home),
                FloatingNavItem("calendar", "Calendário", Icons.Outlined.CalendarMonth),
                FloatingNavItem("subjects", "Assuntos", Icons.AutoMirrored.Outlined.MenuBook),
                FloatingNavItem("profile", "Perfil", Icons.Outlined.Person)
            ),
            selectedKey = "home",
            onSelect = {}
        )
        FloatingTextButton("Agendar", onClick = {})
    }
}

@Preview(name = "Componentes claro", widthDp = 380, heightDp = 1400)
@Composable
private fun ComponentsLightPreview() {
    StudyTheme(darkTheme = false) { ComponentsSample() }
}

@Preview(name = "Componentes escuro", widthDp = 380, heightDp = 1400)
@Composable
private fun ComponentsDarkPreview() {
    StudyTheme(darkTheme = true) { ComponentsSample() }
}
