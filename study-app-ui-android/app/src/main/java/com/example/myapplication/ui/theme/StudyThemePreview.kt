package com.example.myapplication.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.components.StudyLogo

/** Página de amostra do tema: só para preview, não entra em nenhuma tela. */
@Composable
private fun StudyThemeSample() {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .background(colors.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudyLogo(modifier = Modifier.size(40.dp))
            Text("Study App", style = StudyTextStyles.cardTitle, color = colors.onBackground)
        }
        Text("Boa noite", style = StudyTextStyles.greeting, color = colors.onBackground)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.primary, MaterialTheme.shapes.extraLarge)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Próxima revisão", style = StudyTextStyles.secondary, color = colors.onPrimary)
            Text("Funções do 2º grau", style = StudyTextStyles.heroTitle, color = colors.onPrimary)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceContainer, MaterialTheme.shapes.large)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Também para hoje", style = StudyTextStyles.cardTitle, color = colors.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Revolução Francesa", style = StudyTextStyles.body, color = colors.onSurface)
                SampleTag("hoje", colors.primaryContainer, colors.onPrimaryContainer)
                SampleTag("atrasada", colors.errorContainer, colors.error)
            }
            Text("etapa 3 de 6 · 25 min", style = StudyTextStyles.secondary.tabularNumbers, color = colors.onSurfaceVariant)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            for (level in 0 until StudyExtraColors.ActivityLevels) {
                Box(
                    Modifier
                        .size(16.dp)
                        .background(MaterialTheme.studyColors.activityLevel(level), RoundedCornerShape(2.dp))
                )
            }
        }

        Text("24:59", style = StudyTextStyles.timer, color = colors.onBackground)
        Button(onClick = {}, modifier = Modifier.fillMaxWidth(), shape = CircleShape) {
            Text("Revisar", style = StudyTextStyles.buttonPrimary)
        }
    }
}

@Composable
private fun SampleTag(text: String, container: Color, content: Color) {
    Text(
        text = text,
        style = StudyTextStyles.tag,
        color = content,
        modifier = Modifier
            .background(container, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Preview(name = "Seixo claro", widthDp = 360)
@Composable
private fun StudyThemeLightPreview() {
    StudyTheme(darkTheme = false) { StudyThemeSample() }
}

@Preview(name = "Seixo escuro", widthDp = 360)
@Composable
private fun StudyThemeDarkPreview() {
    StudyTheme(darkTheme = true) { StudyThemeSample() }
}
