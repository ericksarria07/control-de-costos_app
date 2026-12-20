package com.ericksv.gastos.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.ericksv.gastos.data.MonthNet
import com.ericksv.gastos.data.Saving
import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.SavingsShare
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

@Composable
private fun savedColor() = if (isSystemInDarkTheme()) Color(0xFF5FD3A0) else Color(0xFF0E8A5F)

@Composable
private fun freeColor() = if (isSystemInDarkTheme()) Color(0xFFFFB95C) else Color(0xFFD08A14)

@Composable
fun SavingsScreen(state: UiState, vm: AppViewModel) {
    if (!state.loaded) return
    // -1: cerrado, 0: nuevo ahorro, -2: nuevo retiro, otro: id que se edita
    var editing by rememberSaveable { mutableStateOf(-1L) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { TotalCard(state) }
        item { MonthSwitcher(state.month, vm::moveMonth, Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        item {
            Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SavingsRing(state)
                Breakdown(state)
                Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ editing = 0 }, Modifier.weight(1f)) { Text("Guardar", Modifier.padding(vertical = 6.dp)) }
                    OutlinedButton(
                        { editing = -2 }, Modifier.weight(1f),
                        enabled = state.savingsTotal.cordobas > 0 || state.savingsTotal.dollars > 0,
                    ) { Text("Retirar", Modifier.padding(vertical = 6.dp)) }
                }
            }
        }
        item { SectionTitle("Lo que te sobró en los últimos 6 meses") }
        item { HistoryBars(state.history, state.month, Modifier.padding(horizontal = 20.dp)) }
        if (state.savings.isNotEmpty()) item { SectionTitle("Movimientos de tu ahorro este mes") }
        items(state.savings, key = { it.id }) { item ->
            Row(
                Modifier.fillMaxWidth().clickable { editing = item.id }.padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.note.ifBlank { if (item.isWithdrawal) "Retiro" else "Ahorro" }, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        LocalDate.parse(item.date).dayLabel(), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val usd = item.usdCents
                    Text(
                        (if (item.isWithdrawal) "−" else "+") + Money.format(usd ?: item.amountCents, usd != null),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (item.isWithdrawal) MaterialTheme.colorScheme.onSurface else savedColor(),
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
    }
    val current = state.savings.firstOrNull { it.id == editing }
    if (editing == 0L || editing == -2L || current != null) {
        SavingDialog(state, current, current?.isWithdrawal ?: (editing == -2L), vm) { editing = -1 }
    }
}

/** Todo lo ahorrado, sin importar el mes que se esté viendo. */
@Composable
private fun TotalCard(state: UiState) {
    val total = state.savingsTotal
    val inCordobas = state.savingsInCordobas
    val colors = if (isSystemInDarkTheme()) listOf(Color(0xFF14533F), Color(0xFF0B6B4A)) else listOf(Color(0xFF14533F), Color(0xFF0B7A54))
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .background(Brush.linearGradient(colors), MaterialTheme.shapes.large).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("Total ahorrado", color = Color.White, style = MaterialTheme.typography.bodyMedium)
        Text(
            if (inCordobas != null) state.money(inCordobas) else "${state.money(total.cordobas)} y ${Money.format(total.dollars, true)}",
            color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.displaySmall,
        )
        val detail = when {
            total.dollars == 0L && total.cordobas == 0L -> "Toca Guardar para anotar tu primer ahorro"
            total.dollars == 0L -> "Suma de todos los meses, menos tus retiros"
            inCordobas == null -> "Conéctate a internet para sumar los dólares"
            else -> "${state.money(total.cordobas)} en córdobas y ${Money.format(total.dollars, true)} al cambio oficial"
        }
        Text(detail, color = Color.White, style = MaterialTheme.typography.bodyMedium)
    }
}

/** El anillo completo son los ingresos: lo guardado, lo que sobra sin guardar y, en gris, lo gastado. */
@Composable
private fun SavingsRing(state: UiState) {
    val share = SavingsShare.of(state.income, state.spent, state.saved)
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val spec = tween<Float>(900, easing = FastOutSlowInEasing)
    val saved by animateFloatAsState(if (shown) share.saved else 0f, spec, label = "guardado")
    val total by animateFloatAsState(if (shown) share.saved + share.free else 0f, spec, label = "sobrante")
    val track = MaterialTheme.colorScheme.surfaceVariant
    val savedColor = savedColor()
    val freeColor = freeColor()
    Box(Modifier.padding(vertical = 12.dp).widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 26.dp.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arc = Size(size.width - stroke, size.height - stroke)
            fun ring(color: Color, fraction: Float) {
                if (fraction > 0f) {
                    drawArc(color, -90f, 360f * fraction, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
            drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
            if (total > saved) ring(freeColor, total)
            ring(savedColor, saved)
        }
        Column(Modifier.padding(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (state.balance < 0) "Te faltó" else "Te sobra", style = MaterialTheme.typography.bodyMedium)
            Text(
                state.money(abs(state.balance)), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium,
                color = if (state.balance < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            val detail = when {
                state.income == 0L -> "Anota tus ingresos para ver tu ahorro"
                state.balance < 0 -> "Gastaste más de lo que ingresaste"
                else -> "${share.percent} % de tus ingresos"
            }
            Text(
                detail, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Breakdown(state: UiState) {
    val pending = SavingsShare.of(state.income, state.spent, state.saved).pendingCents
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LegendRow(
            savedColor(), if (state.saved < 0) "Retiraste de tu ahorro" else "Ya guardaste", state.money(abs(state.saved)),
        )
        LegendRow(freeColor(), "Te sobra sin guardar", state.money(pending))
        LegendRow(MaterialTheme.colorScheme.outlineVariant, "Gastaste", state.money(state.spent))
        if (state.saved > state.balance.coerceAtLeast(0)) {
            Text(
                "Guardaste más de lo que te sobró este mes.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(12.dp).background(color, CircleShape))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

/** Barras hacia arriba si sobró y hacia abajo si faltó. Todas comparten la misma escala. */
@Composable
private fun HistoryBars(history: List<MonthNet>, selected: YearMonth, modifier: Modifier) {
    val up = history.maxOfOrNull { it.net }?.coerceAtLeast(0) ?: 0
    val down = history.minOfOrNull { it.net }?.coerceAtMost(0)?.let(::abs) ?: 0
    val range = (up + down).coerceAtLeast(1)
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val grow by animateFloatAsState(if (shown) 1f else 0f, tween(900, easing = FastOutSlowInEasing), label = "barras")
    val strong = savedColor()
    val soft = strong.copy(alpha = 0.45f)
    val negative = MaterialTheme.colorScheme.error
    val axis = MaterialTheme.colorScheme.outlineVariant
    val summary = history.joinToString { "${YearMonth.parse(it.month).label()}: ${Money.format(it.net)}" }
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = summary }) {
        Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(140.dp)) {
            val slot = size.width / history.size.coerceAtLeast(1)
            val width = slot * 0.56f
            val zero = size.height * up / range
            val radius = CornerRadius(6.dp.toPx())
            history.forEachIndexed { index, item ->
                val height = size.height * abs(item.net) / range * grow
                val color = when {
                    item.net < 0 -> negative
                    item.month == selected.toString() -> strong
                    else -> soft
                }
                drawRoundRect(
                    color, Offset(slot * index + (slot - width) / 2, if (item.net < 0) zero else zero - height),
                    Size(width, height), radius,
                )
            }
            drawLine(axis, Offset(0f, zero), Offset(size.width, zero), 1.dp.toPx())
        }
        Row(Modifier.padding(top = 6.dp)) {
            history.forEach { item ->
                val current = item.month == selected.toString()
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        YearMonth.parse(item.month).shortLabel(), maxLines = 1, style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                    )
                    Text(
                        Money.compact(item.net), maxLines = 1, style = MaterialTheme.typography.labelSmall,
                        color = if (item.net < 0) negative else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingDialog(
    state: UiState, item: Saving?, withdrawal: Boolean, vm: AppViewModel, onDismiss: () -> Unit,
) {
    val date = rememberSaveable {
        item?.date ?: LocalDate.now().let { if (YearMonth.from(it) == state.month) it else state.month.atEndOfMonth() }.toString()
    }
    var usd by rememberSaveable { mutableStateOf(
            // Al retirar se empieza por la moneda en la que hay dinero.
            if (item != null) item.usdCents != null else withdrawal && state.savingsTotal.cordobas == 0L,
        ) }
    var amount by rememberSaveable { mutableStateOf(item?.let { Money.toInput(it.usdCents ?: it.amountCents) }.orEmpty()) }
    var rateText by rememberSaveable { mutableStateOf(item?.rate?.let(Exchange::toInput).orEmpty()) }
    var rateHint by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf(item?.note.orEmpty()) }
    var askDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(usd) {
        if (usd && rateText.isEmpty()) {
            rateHint = "Consultando la tasa oficial…"
            val found = vm.officialRate(LocalDate.parse(date))
            if (rateText.isEmpty() && found != null) rateText = Exchange.toInput(found.value)
            rateHint = when (found?.date) {
                null -> "No se pudo consultar. Escribe la tasa."
                date -> "Oficial del Banco Central. Puedes cambiarla."
                else -> "Última guardada, del ${LocalDate.parse(found.date).fullLabel()}"
            }
        }
    }
    val typed = Money.parse(amount) ?: 0
    val rate = Exchange.parse(rateText)
    val cents = if (usd) rate?.let { Exchange.toCordobas(typed, it) } else typed.takeIf { it > 0 }

    // Al editar un retiro, su propio monto vuelve a estar disponible.
    val own = item?.takeIf { it.isWithdrawal && (it.usdCents != null) == usd }?.let { it.usdCents ?: it.amountCents } ?: 0
    val available = (if (usd) state.savingsTotal.dollars else state.savingsTotal.cordobas) + own
    val tooMuch = withdrawal && typed > available
    val name = if (withdrawal) "retiro" else "ahorro"

    if (askDelete && item != null) {
        ConfirmDialog("¿Borrar este $name?", "No se puede deshacer.", "Borrar", { askDelete = false }) {
            vm.deleteSaving(item)
            onDismiss()
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.safeDrawingPadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = {
            Text(if (item != null) "Editar $name" else if (withdrawal) "Retirar de tu ahorro" else "Guardar dinero")
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    (if (withdrawal) "Si vas a gastar este dinero, anótalo también como gasto." else "Anota lo que apartaste. No cuenta como gasto.") +
                        " Fecha: ${LocalDate.parse(date).fullLabel()}.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                CurrencyToggle(usd) { usd = it }
                AmountField(amount, { amount = it }, "Monto", usd = usd)
                if (withdrawal) {
                    Text(
                        (if (tooMuch) "No te alcanza. " else "") + "Tienes ${Money.format(available, usd)} ahorrado en esta moneda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (tooMuch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (usd) {
                    OutlinedTextField(
                        rateText, { rateText = it.take(9); rateHint = "Tasa escrita por ti" }, Modifier.fillMaxWidth(),
                        singleLine = true, label = { Text("Córdobas por dólar") }, supportingText = { Text(rateHint) },
                        isError = rateText.isNotEmpty() && rate == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    if (cents != null) Text("Equivale a ${Money.format(cents)}", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedTextField(
                    note, { note = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Nota (opcional)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                if (item != null) {
                    TextButton({ askDelete = true }) { Text("Borrar $name", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = cents != null && !tooMuch,
                onClick = {
                    vm.saveSaving(
                        Saving(
                            item?.id ?: 0, cents ?: 0, date, note.trim(),
                            usdCents = if (usd) typed else null, rate = if (usd) rate else null,
                            isWithdrawal = withdrawal,
                        ),
                    )
                    onDismiss()
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
