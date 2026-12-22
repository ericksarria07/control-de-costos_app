package com.ericksv.gastos.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.domain.DayHeat
import java.time.LocalDate

/** Un círculo por día: cuanto más se gastó, más fuerte el color. Al tocar uno se abren sus gastos debajo. */
@Composable
fun MonthCalendar(state: UiState, onOpen: (Long) -> Unit) {
    val expenses = remember(state.movements) { state.movements.filter { !it.isIncome } }
    val byDay = remember(state.month, expenses) { DayHeat.byDay(state.month, expenses.map { it.date to it.amountCents }) }
    val top = byDay.max()
    val today = LocalDate.now()
    // Cero es ninguno. Se cierra al cambiar de mes; [last] mantiene el contenido mientras se cierra.
    var open by rememberSaveable(state.month) { mutableIntStateOf(0) }
    var last by rememberSaveable(state.month) { mutableIntStateOf(1) }
    val before = state.month.atDay(1).dayOfWeek.value - 1

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 460.dp).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clearAndSetSemantics {}) {
                "LMMJVSD".forEach {
                    Text(
                        it.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            for (week in 0 until (before + byDay.size + 6) / 7) {
                Row(Modifier.fillMaxWidth()) {
                    for (column in 0 until 7) {
                        val day = week * 7 + column - before + 1
                        Box(Modifier.weight(1f).aspectRatio(1f)) {
                            if (day in 1..byDay.size) {
                                Day(state.month.atDay(day), byDay[day - 1], top, today, state::money, open == day) {
                                    open = if (open == day) 0 else day.also { last = it }
                                }
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(open > 0, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            val date = state.month.atDay(last)
            Column(Modifier.padding(top = 12.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    Text(date.weekLabel().replaceFirstChar { it.uppercase() }, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (byDay[last - 1] > 0) state.money(byDay[last - 1]) else "Sin gastos", style = MaterialTheme.typography.titleMedium,
                    )
                }
                expenses.filter { it.date == date.toString() }.forEach { MovementRow(it, state) { onOpen(it.id) } }
            }
        }
    }
}

@Composable
private fun Day(date: LocalDate, cents: Long, top: Long, today: LocalDate, money: (Long) -> String, open: Boolean, onClick: () -> Unit) {
    val ahead = date > today && cents == 0L
    val fill = when {
        open -> appColors.block
        ahead -> Color.Transparent
        cents == 0L -> appColors.panel
        // Como en las categorías, solo el día más caro lleva el color completo.
        cents == top -> appColors.spent
        else -> lerp(appColors.panel, appColors.spent, 0.12f + 0.66f * DayHeat.intensity(cents, top))
    }
    val ink = when {
        cents == 0L && !open -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (ahead) 0.5f else 1f)
        // En este punto el blanco y el negro contrastan igual con el fondo.
        fill.luminance() > 0.18f -> Color.Black
        else -> Color.White
    }
    Box(
        Modifier.fillMaxSize().padding(2.5.dp).clip(CircleShape).background(fill)
            .then(if (date == today) Modifier.border(2.dp, appColors.yours, CircleShape) else Modifier)
            .then(
                if (ahead) Modifier.clearAndSetSemantics {}
                else Modifier.clickable(onClickLabel = if (open) "Ocultar gastos" else "Ver gastos", onClick = onClick)
                    .semantics(mergeDescendants = true) { selected = open },
            ),
        Alignment.Center,
    ) {
        val label = "${date.weekLabel()}, ${if (cents > 0) money(cents) else "sin gastos"}"
        Text(
            "${date.dayOfMonth}", Modifier.clearAndSetSemantics { contentDescription = label },
            style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1, softWrap = false,
        )
    }
}
