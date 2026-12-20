package com.ericksv.gastos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.domain.Money

@Composable
fun BudgetsScreen(state: UiState, onMove: (Long) -> Unit, onSet: (Category, Long?) -> Unit) {
    if (!state.loaded) return
    var editing by rememberSaveable { mutableStateOf(0L) }
    val categories = state.categories.filter { !it.isIncome && !it.archived }.sortedBy { it.budgetCents == null }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 4.dp)) {
        item { MonthSwitcher(state.month, onMove, Modifier.padding(horizontal = 20.dp)) }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Límites por mes", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Toca una categoría para poner su límite. Te avisaré al 80 % y al llegar al 100 %.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        items(categories, key = { it.id }) { item ->
            val row = Modifier.fillMaxWidth().clickable { editing = item.id }
                .padding(horizontal = 20.dp, vertical = 14.dp)
            val limit = item.budgetCents
            if (limit != null) {
                BudgetBar(item.name, state.spentByCategory[item.id] ?: 0, limit, state::money, row)
            } else {
                Row(row) {
                    Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text("Poner límite", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    categories.firstOrNull { it.id == editing }?.let { item ->
        var text by rememberSaveable(item.id) { mutableStateOf(item.budgetCents?.let { Money.toInput(it) }.orEmpty()) }
        val cents = Money.parse(text) ?: 0
        AlertDialog(
            onDismissRequest = { editing = 0 },
            title = { Text("Límite de ${item.name}") },
            text = { AmountField(text, { text = it }, state.currency, "Límite mensual") },
            confirmButton = {
                TextButton({ onSet(item, cents); editing = 0 }, enabled = cents > 0) { Text("Guardar") }
            },
            dismissButton = {
                if (item.budgetCents != null) TextButton({ onSet(item, null); editing = 0 }) { Text("Quitar límite") }
                TextButton({ editing = 0 }) { Text("Cancelar") }
            },
        )
    }
}
