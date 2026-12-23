package com.example.myapplication.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import com.example.myapplication.ui.design.LocalInsideCard
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.spacing
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.tabularNumbers
import com.example.myapplication.ui.theme.studyColors

/** How much a [SurfaceCard] stands out from the page. */
/** Espaço interno dos cartões: 16 a 20 dp pelo design system. */
private val CARD_PADDING = 20.dp

enum class SurfaceTone {
    /** Superfície: cartões comuns, separados do fundo só pelo tom. */
    RAISED,

    /** Tom suave: um aviso ou resumo que apoia o conteúdo principal. */
    TONAL,

    /** Atenção: algo a conferir que não é erro, como cartões de uma página do Notion que mudou. */
    ATTENTION
}

/**
 * The app's only card. Pages put content in it instead of styling `Card` again,
 * so radius, colour and inner spacing stay the same everywhere.
 */
@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    tone: SurfaceTone = SurfaceTone.RAISED,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = CARD_PADDING,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(
        containerColor = when (tone) {
            SurfaceTone.TONAL -> MaterialTheme.colorScheme.primaryContainer
            SurfaceTone.ATTENTION -> MaterialTheme.studyColors.attentionContainer
            SurfaceTone.RAISED -> MaterialTheme.colorScheme.surfaceContainer
        },
        contentColor = when (tone) {
            SurfaceTone.TONAL -> MaterialTheme.colorScheme.onPrimaryContainer
            SurfaceTone.ATTENTION, SurfaceTone.RAISED -> MaterialTheme.colorScheme.onSurface
        }
    )
    val inner: @Composable ColumnScope.() -> Unit = {
        CompositionLocalProvider(LocalInsideCard provides (tone == SurfaceTone.RAISED)) {
            Column(Modifier.fillMaxWidth().padding(contentPadding), content = content)
        }
    }

    if (onClick == null) {
        Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = colors, content = inner)
    } else {
        Card(onClick, modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = colors, content = inner)
    }

}

/** Title of a page section, with an optional text action at the end. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionDescription: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = StudyTextStyles.cardTitle,
            color = LocalContentColor.current,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (actionLabel != null && onAction != null) {
            TextLink(actionLabel, onClick = onAction, description = actionDescription)
        }

    }
}

/** A number with what it counts, for summaries. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Column(modifier.semantics(mergeDescendants = true) {}) {

        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(MaterialTheme.spacing.small))
        }

        Text(
            text = value,
            style = StudyTextStyles.subtitle.tabularNumbers,
            color = LocalContentColor.current,
            maxLines = 1
        )
        Text(
            text = label,
            style = StudyTextStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
