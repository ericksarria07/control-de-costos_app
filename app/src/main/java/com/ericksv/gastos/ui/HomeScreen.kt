package com.ericksv.gastos.ui

import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import java.time.YearMonth
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import com.ericksv.gastos.R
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.data.CurrencyExchange
import com.ericksv.gastos.data.Movement
import com.ericksv.gastos.domain.CopyReminder
import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun HomeScreen(
    state: UiState, onMove: (Long) -> Unit, onOpen: (Long) -> Unit, onOpenExchange: (Long) -> Unit,
    storyMonth: YearMonth?, onStory: () -> Unit, onDismissStory: () -> Unit,
    copyDue: Boolean, onDeleteMovement: (Movement) -> Unit, onDeleteExchange: (CurrencyExchange) -> Unit,
    onSearch: () -> Unit, onSettings: () -> Unit, onLimits: () -> Unit, onNothing: () -> Unit, onDollars: (Boolean) -> Unit,
) {
    if (!state.loaded) return
    val budgets = state.categories.filter { !it.archived && it.budgetCents != null }
    val movements = state.movements.groupBy { it.date }
    val exchanges = state.exchanges.groupBy { it.date }
    val days = (movements.keys + exchanges.keys).sortedDescending()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBarSpace.current)) {
        item {
            MonthSwitcher(state.month, onMove, Modifier.padding(start = 20.dp, end = 8.dp)) {
                IconButton(onSearch) { Icon(Icons.Default.Search, "Buscar") }
                IconButton(onSettings) { Icon(Icons.Default.Settings, "Ajustes") }
            }
        }
        if (storyMonth != null) item(key = "historia") { StoryCard(storyMonth, onStory, onDismissStory) }
        item { Balance(state, onDollars) }
        if (state.month == YearMonth.now()) item(key = "racha") { StreakRow(state.streak, onNothing) }
        if (copyDue) {
            item {
                Text(
                    "La copia automática lleva ${CopyReminder.DAYS} días o más sin hacerse. Toca para revisarla.",
                    Modifier.fillMaxWidth().clickable(onClick = onSettings).padding(horizontal = 20.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyMedium, color = appColors.yours,
                )
            }
        }
        if (budgets.isNotEmpty()) {
            item { SectionTitle("Límites") }
            items(budgets, key = { "p${it.id}" }) {
                BudgetBar(
                    it.name, state.spentByCategory[it.id] ?: 0, it.budgetCents ?: 0, state::money,
                    Modifier.clickable(onClickLabel = "Cambiar límite", onClick = onLimits)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
        if (days.isEmpty()) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    EmptyNote(
                        "Nada anotado este mes", "Toca + para anotar un gasto, un ingreso o un cambio.",
                        R.drawable.ilustracion_vacio_recibo,
                    )
                }
            }
        }
        if (days.isNotEmpty()) item { SectionTitle("Movimientos") }
        days.forEach { date ->
            val day = LocalDate.parse(date)
            val moves = movements[date].orEmpty()
            item(key = date) { HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant) }
            // El día se escribe una vez, en el margen de su primer renglón.
            itemsIndexed(moves, key = { _, it -> it.id }) { i, it ->
                SwipeToDelete({ onDeleteMovement(it) }) {
                    MovementRow(it, state, margin = { DayMargin(day.takeIf { i == 0 }) }) { onOpen(it.id) }
                }
            }
            itemsIndexed(exchanges[date].orEmpty(), key = { _, it -> "c${it.id}" }) { i, it ->
                SwipeToDelete({ onDeleteExchange(it) }) {
                    ExchangeRow(it, margin = { DayMargin(day.takeIf { i == 0 && moves.isEmpty() }) }) { onOpenExchange(it.id) }
                }
            }
        }
    }
}

/** Invitación a ver las historias del mes que terminó. */
@Composable
private fun StoryCard(month: YearMonth, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val ink = MaterialTheme.colorScheme.surface
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.onSurface).clickable(onClickLabel = "Ver historias", onClick = onOpen)
            .padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).background(appColors.block, CircleShape), Alignment.Center) {
            Icon(Icons.Default.PlayArrow, null, tint = Color.White)
        }
        Text("Ver las historias de ${month.monthName()}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = ink)
        IconButton(onDismiss) { Icon(Icons.Default.Close, "Quitar", tint = ink) }
    }
}

@Composable
private fun Balance(state: UiState, onDollars: (Boolean) -> Unit) {
    val short = state.balance < 0
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)) {
        Box {
            LiquidBalance(
                if (short) "Te faltan" else "Te quedan", state.total(abs(state.balance)), short, state.income, state.spent,
            )
            if (state.rate != null) CurrencyView(state.inDollars, onDollars, Modifier.align(Alignment.TopEnd).padding(12.dp))
        }
        // La misma cuenta, escrita: lo que entró, menos lo que salió.
        Column(Modifier.padding(top = 14.dp)) {
            SumRow("Ingresaste", state.total(state.income))
            SumRow("Gastaste", (if (state.spent > 0) "−" else "") + state.total(state.spent))
            SumTotal(
                if (short) "Te faltan" else "Te quedan", state.total(abs(state.balance)),
                if (short) MaterialTheme.colorScheme.error else appColors.yours,
            )
        }
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (state.hasDollars) {
                Detail("${state.money(state.cordobaBalance)} en córdobas y ${Money.format(state.dollarBalance, usd = true)} en dólares")
            }
            Detail(rateLabel(state))
        }
    }
}

private fun rateLabel(state: UiState): String {
    val rate = state.rate ?: return "Conéctate a internet para ver el dólar oficial"
    val date = LocalDate.parse(rate.date)
    val day = if (date == LocalDate.now()) "hoy" else date.fullLabel()
    return (if (state.inDollars) "Al dólar oficial de " else "Dólar oficial ") + "${Exchange.format(rate.value)}, $day"
}

@Composable
fun SectionTitle(text: String) = Text(
    text, Modifier.padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = 8.dp),
    style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 26.sp),
)

/** Deslizar hacia la izquierda borra la fila. Los lectores de pantalla tienen la acción "Borrar". */
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    // Hay que deslizar casi la mitad de la fila: un roce no borra nada. El estado no se guarda: si se deshace el
    // borrado, la fila vuelve con la misma clave y no debe recordar que estaba deslizada, o se borraría otra vez.
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.45f }) }
    SwipeToDismissBox(
        state,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.error).padding(end = 24.dp),
                Alignment.CenterEnd,
            ) { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.onError) }
        },
        modifier = Modifier.semantics { customActions = listOf(CustomAccessibilityAction("Borrar") { onDelete(); true }) },
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() },
    ) { Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() } }
}

@Composable
fun MovementRow(item: Movement, state: UiState, margin: @Composable () -> Unit = {}, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        margin()
        CategoryIcon(state.icons[item.categoryId] ?: "otros")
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
                color = if (item.isIncome) appColors.yours else MaterialTheme.colorScheme.onSurface,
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

@Composable
fun ExchangeRow(item: CurrencyExchange, margin: @Composable () -> Unit = {}, onClick: () -> Unit) {
    val dollars = Money.format(item.usdCents, usd = true)
    val cordobas = Money.format(item.cordobaCents)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        margin()
        CategoryIcon("cambio")
        Column(Modifier.weight(1f)) {
            Text("Cambio", style = MaterialTheme.typography.bodyLarge)
            Detail(item.note.ifBlank { Exchange.effectiveRate(item.usdCents, item.cordobaCents)?.let { "A ${Exchange.format(it)}" }.orEmpty() })
        }
        // Lo que salió arriba y lo que entró debajo, con los mismos signos y colores que el resto de la lista.
        Column(horizontalAlignment = Alignment.End) {
            Text("−" + if (item.toCordobas) dollars else cordobas, style = MaterialTheme.typography.titleMedium)
            Text(
                "+" + if (item.toCordobas) cordobas else dollars, style = MaterialTheme.typography.titleMedium,
                color = appColors.yours,
            )
        }
    }
}
