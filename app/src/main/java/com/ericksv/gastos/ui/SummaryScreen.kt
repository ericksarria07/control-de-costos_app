package com.ericksv.gastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun SummaryScreen(state: UiState, onMove: (Long) -> Unit) {
    if (!state.loaded) return
    val rows = state.spentByCategory.entries.sortedByDescending { it.value }
    val max = rows.firstOrNull()?.value ?: 1
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBarSpace.current)) {
        item { MonthSwitcher(state.month, onMove, Modifier.padding(start = 20.dp, end = 8.dp)) }
        item {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)) {
                Text("Gastaste", style = MaterialTheme.typography.bodyLarge)
                BigAmount(state.money(state.spent), Modifier.fillMaxWidth())
            }
        }
        if (rows.isEmpty()) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    EmptyNote("Sin gastos este mes", "Aquí verás en qué se va tu dinero.")
                }
            }
        }
        itemsIndexed(rows, key = { _, row -> row.key }) { index, (id, cents) ->
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(state.names[id].orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(state.money(cents), style = MaterialTheme.typography.titleMedium)
                }
                // Solo la categoría con más gasto va en negro.
                Box(
                    Modifier.fillMaxWidth((cents.toFloat() / max).coerceAtLeast(0.02f)).height(20.dp)
                        .background(if (index == 0) appColors.spent else appColors.muted, RoundedCornerShape(6.dp)),
                )
                val share = (cents * 100.0 / state.spent).roundToInt()
                Text(
                    if (share == 0) "Menos del 1 % del total" else "$share % del total",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
