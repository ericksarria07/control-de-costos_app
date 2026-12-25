package com.ericksv.gastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

data class Tab(val route: String, val label: String, val icon: ImageVector)

val BarHeight = 64.dp

/** Espacio que las listas dejan abajo para que la barra nunca tape su última fila. */
val LocalBarSpace = compositionLocalOf { 0.dp }

/** Los nombres crecen con la letra del teléfono, pero con un tope para que quepan los cinco. */
private const val MAX_LABEL_SCALE = 1.2f

/** Barra fija al pie, con Anotar en el centro. [modifier] va por dentro del fondo, que llega hasta los bordes. */
@Composable
fun NavBar(tabs: List<Tab>, selected: Int, onSelect: (Tab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_LABEL_SCALE))) {
            Row(modifier.fillMaxWidth().height(BarHeight)) {
                tabs.forEachIndexed { index, tab ->
                    if (index == tabs.size / 2) AddButton(onAdd)
                    TabItem(tab, index == selected) { onSelect(tab) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) appColors.yours else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.weight(1f).fillMaxHeight().selectable(selected, role = Role.Tab, onClick = onClick),
        Arrangement.spacedBy(2.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Icon(tab.icon, null, Modifier.size(24.dp), tint = color)
        Text(tab.label, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun RowScope.AddButton(onClick: () -> Unit) = Box(Modifier.weight(1.1f).fillMaxHeight().padding(vertical = 6.dp, horizontal = 4.dp)) {
    Column(
        Modifier.matchParentSize().clip(Corner).background(appColors.block).clickable(role = Role.Button, onClick = onClick),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Add, null, Modifier.size(24.dp), tint = Color.White)
        Text("Anotar", color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
    }
}
