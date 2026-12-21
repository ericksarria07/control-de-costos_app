package com.ericksv.gastos.ui

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.domain.Money

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(state: UiState, onMove: (Long) -> Unit, onSet: (Category, Long?) -> Unit, onBack: () -> Unit) {
    if (!state.loaded) return
    var editing by rememberSaveable { mutableStateOf(0L) }
    val categories = state.categories.filter { !it.isIncome && !it.archived }.sortedBy { it.budgetCents == null }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Límites mensuales") },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { MonthSwitcher(state.month, onMove, Modifier.padding(start = 20.dp, end = 8.dp)) }
            item {
                Text(
                    "Toca una categoría para poner su límite mensual. Te avisaré al 80 % y al llegar al 100 %.",
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
            }
            items(categories, key = { it.id }) { item ->
                val row = Modifier.fillMaxWidth().clickable { editing = item.id }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                val limit = item.budgetCents
                if (limit != null) {
                    Row(row, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        CategoryIcon(state.icons[item.id] ?: "otros", size = 36.dp)
                        BudgetBar(item.name, state.spentByCategory[item.id] ?: 0, limit, state::money, Modifier.weight(1f))
                    }
                } else {
                    Row(row, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        CategoryIcon(state.icons[item.id] ?: "otros", size = 36.dp)
                        Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Text("Poner límite", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
    categories.firstOrNull { it.id == editing }?.let { item ->
        var text by rememberSaveable(item.id) { mutableStateOf(item.budgetCents?.let { Money.toInput(it) }.orEmpty()) }
        val cents = Money.parse(text) ?: 0
        AppDialog(
            onDismissRequest = { editing = 0 },
            title = { Text("Límite de ${item.name}") },
            text = { AmountField(text, { text = it }, "Límite mensual en córdobas") },
            confirmButton = { DialogButton("Guardar", { onSet(item, cents); editing = 0 }, enabled = cents > 0) },
            dismissButton = {
                if (item.budgetCents != null) DialogTextButton("Quitar límite", { onSet(item, null); editing = 0 }, danger = true)
                DialogTextButton("Cancelar", { editing = 0 })
            },
        )
    }
}
