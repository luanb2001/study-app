package com.example.myapplication.ui.components

import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.myapplication.R
import com.example.myapplication.ui.theme.studyColors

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
