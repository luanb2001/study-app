package com.example.myapplication.ui.components

import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.theme.StudyTextStyles
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.spacing

@Composable
fun EmptyState(
    messageResource: Int,
    vararg formatArgs: Any,
    modifier: Modifier = Modifier
) {
    EmptyState(message = stringResource(messageResource, *formatArgs), modifier = modifier)
}

/**
 * Says that a list is empty and, when there is one, offers the action that fills it.
 * Inside a [SurfaceCard] it replaces the list instead of leaving a blank area.
 */
@Composable
fun EmptyState(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = MaterialTheme.spacing.extraLarge, horizontal = MaterialTheme.spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(MaterialTheme.spacing.small))
        }

        Text(
            text = message,
            style = StudyTextStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            SecondaryButton(actionLabel, onClick = onAction, onCard = true)
        }

    }
}
