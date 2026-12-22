package com.example.myapplication.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.StudyTextStyles

/** Uma aba da barra flutuante. */
data class FloatingNavItem(val key: String, val label: String, val icon: ImageVector)

/**
 * Barra de navegação flutuante: pílula de 64 dp na cor superfície, com sombra, a
 * 16 dp das bordas. A aba ativa vira uma pílula de 48 dp em tom suave com ícone e
 * nome; as outras mostram só o ícone e têm o nome na descrição.
 */
@Composable
fun FloatingNavBar(
    items: List<FloatingNavItem>,
    selectedKey: String,
    onSelect: (FloatingNavItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .floatingShadow(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                .padding(horizontal = 8.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {

            items.forEach { item ->
                NavTab(item, selected = item.key == selectedKey, onClick = { onSelect(item) })
            }

        }
    }
}

@Composable
private fun NavTab(item: FloatingNavItem, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) colors.primaryContainer else Color.Transparent,
        tween(StudyMotion.SELECTION_MILLIS),
        label = "navTabContainer"
    )
    val content by animateColorAsState(
        if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        tween(StudyMotion.SELECTION_MILLIS),
        label = "navTabContent"
    )

    Row(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .background(container, CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .clearAndSetSemantics {
                // O nome vai na descrição mesmo quando aparece, para ser um nó só.
                this.contentDescription = item.label
                this.selected = selected
                this.role = Role.Tab
            }
            .padding(horizontal = if (selected) 16.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(item.icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))

        if (selected) {
            Spacer(Modifier.width(8.dp))
            Text(item.label, style = StudyTextStyles.label, color = content, maxLines = 1)
        }

    }
}
