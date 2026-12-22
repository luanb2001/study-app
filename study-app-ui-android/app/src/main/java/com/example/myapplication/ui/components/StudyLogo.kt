package com.example.myapplication.ui.components

import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.myapplication.R
import com.example.myapplication.ui.theme.studyColors

/**
 * Logo do Study App: livro aberto com fita de marcador, em oliva no tema claro e
 * oliva claro no escuro. Segue o tema escolhido no app, não só o do sistema.
 */
@Composable
fun StudyLogo(
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val logo = if (MaterialTheme.studyColors.isDark) R.drawable.ic_study_logo_dark else R.drawable.ic_study_logo

    Image(
        painter = painterResource(logo),
        contentDescription = contentDescription,
        modifier = modifier
    )
}
