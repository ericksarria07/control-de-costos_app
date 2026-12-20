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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item { MonthSwitcher(state.month, onMove) }
        item {
            Column {
                Text("Gastaste en total", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(state.money(state.spent), style = MaterialTheme.typography.displaySmall)
            }
        }
        if (rows.isEmpty()) item { EmptyNote("Sin gastos este mes", "Aquí verás en qué se va tu dinero.") }
        items(rows, key = { it.key }) { (id, cents) ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(state.names[id].orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(state.money(cents), style = MaterialTheme.typography.titleMedium)
                }
                Box(
                    Modifier.fillMaxWidth((cents.toFloat() / max).coerceAtLeast(0.01f)).height(12.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)),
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
