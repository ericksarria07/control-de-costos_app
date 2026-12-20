package com.ericksv.gastos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.data.Movement
import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import java.time.LocalDate

@Composable
fun HomeScreen(state: UiState, onMove: (Long) -> Unit, onOpen: (Long) -> Unit, onSettings: () -> Unit) {
    if (!state.loaded) return
    val budgets = state.categories.filter { !it.archived && it.budgetCents != null }
    val days = state.movements.groupBy { it.date }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                MonthSwitcher(state.month, onMove, Modifier.weight(1f))
                IconButton(onSettings) { Icon(Icons.Default.Settings, "Ajustes") }
            }
        }
        item { Balance(state) }
        if (budgets.isNotEmpty()) {
            item { SectionTitle("Presupuestos") }
            items(budgets, key = { "p${it.id}" }) {
                BudgetBar(
                    it.name, state.spentByCategory[it.id] ?: 0, it.budgetCents ?: 0, state::money,
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
        if (days.isEmpty()) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    EmptyNote("Nada anotado este mes", "Toca Anotar para registrar un gasto o un ingreso.")
                }
            }
        }
        days.forEach { (date, movements) ->
            item(key = date) { SectionTitle(LocalDate.parse(date).dayLabel()) }
            items(movements, key = { it.id }) { MovementRow(it, state) { onOpen(it.id) } }
        }
    }
}

@Composable
private fun Balance(state: UiState) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Saldo del mes", style = MaterialTheme.typography.bodyMedium)
            Text(
                state.money(state.balance), fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.displaySmall,
            )
            if (state.hasDollars) {
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Figure("En córdobas", state.money(state.cordobaBalance), Modifier.weight(1f))
                    Figure("En dólares", Money.format(state.dollarBalance, usd = true), Modifier.weight(1f))
                }
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Figure("Gastaste", state.money(state.spent), Modifier.weight(1f))
                Figure("Ingresaste", state.money(state.income), Modifier.weight(1f))
            }
            Text(rateLabel(state), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun rateLabel(state: UiState): String {
    val rate = state.rate ?: return "Dólar oficial: conéctate a internet para consultarlo"
    val date = LocalDate.parse(rate.date)
    val day = if (date == LocalDate.now()) "hoy" else date.fullLabel()
    return "Dólar oficial: ${Exchange.format(rate.value)} ($day)"
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier) = Column(modifier) {
    Text(label, style = MaterialTheme.typography.bodySmall)
    Text(value, style = MaterialTheme.typography.titleMedium)
}

@Composable
fun SectionTitle(text: String) = Text(
    text, Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun MovementRow(item: Movement, state: UiState, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(state.names[item.categoryId].orEmpty(), style = MaterialTheme.typography.bodyLarge)
            if (item.note.isNotBlank()) {
                Text(
                    item.note, maxLines = 2, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            val usd = item.usdCents
            Text(
                (if (item.isIncome) "+" else "−") + Money.format(usd ?: item.amountCents, usd != null),
                style = MaterialTheme.typography.titleMedium,
                color = if (item.isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            if (usd != null) {
                Text(
                    state.money(item.amountCents), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
