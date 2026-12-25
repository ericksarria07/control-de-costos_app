package com.ericksv.gastos.ui

import java.time.LocalDate
import com.ericksv.gastos.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SummaryScreen(state: UiState, onMove: (Long) -> Unit, onPick: (YearMonth) -> Unit, onOpen: (Long) -> Unit) {
    if (!state.loaded) return
    val rows = state.spentByCategory.entries.sortedByDescending { it.value }
    val max = rows.firstOrNull()?.value ?: 1
    // Una sola categoría abierta a la vez; se cierra al cambiar de mes.
    var open by rememberSaveable(state.month) { mutableStateOf<Long?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBarSpace.current)) {
        item { MonthSwitcher(state.month, onMove, Modifier.padding(start = 20.dp, end = 8.dp)) }
        item {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)) {
                Text("Gastaste", style = MaterialTheme.typography.bodyLarge)
                BigAmount(state.money(state.spent), Modifier.fillMaxWidth())
                comparison(state, state.spent, state.previousSpent, whole = true)?.let { (text, color) ->
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
                }
            }
        }
        item { SectionTitle("Últimos 6 meses") }
        item {
            MonthBars(
                state.spendHistory, state.month, appColors.spent, appColors.muted,
                onPick = onPick, modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        if (rows.isEmpty()) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    EmptyNote("Sin gastos este mes", "Cuando anotes uno, saldrá aquí por día y por categoría.", R.drawable.ilustracion_vacio_barras)
                }
            }
        } else {
            item { SectionTitle("Por día") }
            item(key = "calendario") { MonthCalendar(state, onOpen) }
            item { SectionTitle("Por categoría") }
        }
        itemsIndexed(rows, key = { _, row -> row.key }) { index, (id, cents) ->
            val expanded = open == id
            Column {
                CategoryRow(state, id, cents, max, first = index == 0, expanded) { open = if (expanded) null else id }
                AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        val items = state.movements.filter { !it.isIncome && it.categoryId == id }
                        items.forEachIndexed { i, item ->
                            val day = item.date.takeIf { i == 0 || items[i - 1].date != it }
                            MovementRow(item, state, margin = { DayMargin(day?.let(LocalDate::parse)) }) { onOpen(item.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(
    state: UiState, id: Long, cents: Long, max: Long, first: Boolean, expanded: Boolean, onToggle: () -> Unit,
) {
    val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "flecha")
    Column(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = if (expanded) "Ocultar movimientos" else "Ver movimientos", onClick = onToggle)
            .semantics { stateDescription = if (expanded) "Abierta" else "Cerrada" }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(state.icons[id] ?: "otros", size = 36.dp)
            Text(state.names[id].orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(state.money(cents), style = MaterialTheme.typography.titleMedium)
            Icon(Icons.Default.KeyboardArrowDown, null, Modifier.graphicsLayer { rotationZ = turn })
        }
        // Solo la categoría con más gasto va en negro.
        Box(
            Modifier.fillMaxWidth((cents.toFloat() / max).coerceAtLeast(0.02f)).height(20.dp)
                .background(if (first) appColors.spent else appColors.muted, RoundedCornerShape(6.dp)),
        )
        val share = (cents * 100.0 / state.spent).roundToInt()
        Detail(if (share == 0) "Menos del 1 % del total" else "$share % del total")
        comparison(state, cents, state.previousByCategory[id] ?: 0, whole = false)?.let { (text, color) ->
            Text(text, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}

/**
 * Frente al mes anterior, hasta el mismo día si el mes sigue en curso. Menos gasto va en azul, porque es dinero
 * que sigue siendo tuyo; más gasto, en el color de lo que salió. Null si no hay nada que comparar.
 */
@Composable
private fun comparison(state: UiState, now: Long, before: Long, whole: Boolean): Pair<String, Color>? {
    val previous = state.month.minusMonths(1)
    val name = previous.monthName()
    val period = if (state.comparedUntil < previous.lengthOfMonth()) "entre el 1 y el ${state.comparedUntil} de $name" else "en $name"
    val gap = now - before
    val hadAny = state.spendHistory.any { it.month == previous && it.cents > 0 } || before > 0
    return when {
        before == 0L && (!whole || !hadAny) -> if (whole) null else "No tuvo gastos $period" to MaterialTheme.colorScheme.onSurfaceVariant
        gap == 0L -> "Igual que $period" to MaterialTheme.colorScheme.onSurfaceVariant
        gap < 0 -> "${state.money(abs(gap))} menos que $period" to appColors.yours
        else -> "${state.money(gap)} más que $period" to MaterialTheme.colorScheme.onSurface
    }
}

fun monthsBetween(from: YearMonth, to: YearMonth) = ChronoUnit.MONTHS.between(from, to)
