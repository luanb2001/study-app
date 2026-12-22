package com.example.myapplication.ui.components

import com.example.myapplication.ui.theme.StudyTextStyles
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A secondary action shown only as text, aligned with the page margins. */
@Composable
fun TextLink(
    @StringRes label: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    TextLink(stringResource(label), onClick, modifier, description)
}

@Composable
fun TextLink(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, description: String? = null) {
    Text(
        text = label,
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (description != null) contentDescription = description }
            .heightIn(min = 48.dp)
            .wrapContentHeight(),
        style = StudyTextStyles.button,
        color = MaterialTheme.colorScheme.primary
    )
}
