package com.ericksv.gastos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.data.Movement
import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementScreen(id: Long, state: UiState, vm: AppViewModel, onClose: () -> Unit) {
    var original by remember { mutableStateOf<Movement?>(null) }
    var ready by rememberSaveable { mutableStateOf(id == 0L) }
    var isIncome by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf(0L) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var note by rememberSaveable { mutableStateOf("") }
    var inUsd by rememberSaveable { mutableStateOf(false) }
    var rateText by rememberSaveable { mutableStateOf("") }
    var rateEdited by rememberSaveable { mutableStateOf(false) }
    // Fecha para la que ya se buscó la tasa, y fecha real de la tasa encontrada.
    var rateFor by rememberSaveable { mutableStateOf("") }
    var rateDate by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var askDelete by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(id) {
        if (id != 0L) {
            val item = vm.movement(id) ?: return@LaunchedEffect onClose()
            original = item
            if (!ready) {
                isIncome = item.isIncome
                amount = Money.toInput(item.usdCents ?: item.amountCents)
                if (item.usdCents != null && item.rate != null) {
                    inUsd = true
                    rateText = Exchange.toInput(item.rate)
                    // Si no coincide con la oficial guardada, se respeta como escrita a mano.
                    val saved = vm.savedRate(LocalDate.parse(item.date))
                    rateEdited = saved?.value != item.rate
                    rateFor = item.date
                    rateDate = saved?.date.orEmpty()
                }
                categoryId = item.categoryId
                date = item.date
                note = item.note
                ready = true
            }
        } else if (amount.isEmpty()) {
            focus.requestFocus()
        }
    }

    LaunchedEffect(ready, inUsd, date, rateEdited, rateFor) {
        if (ready && inUsd && !rateEdited && rateFor != date) {
            val found = vm.officialRate(LocalDate.parse(date))
            rateText = found?.let { Exchange.toInput(it.value) }.orEmpty()
            rateDate = found?.date.orEmpty()
            rateFor = date
        }
    }
    val amountCents = Money.parse(amount) ?: 0
    val rate = Exchange.parse(rateText).takeIf { rateEdited || rateFor == date }
    val cordobas = if (inUsd) rate?.let { Exchange.toCordobas(amountCents, it) } else amountCents.takeIf { it > 0 }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            title = { Text(if (id == 0L) "Anotar" else "Editar") },
            navigationIcon = { IconButton(onClose) { Icon(Icons.Default.Close, "Cerrar") } },
            actions = {
                if (original != null) {
                    IconButton({ askDelete = true }) { Icon(Icons.Default.Delete, "Borrar movimiento") }
                }
            },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Gasto" to false, "Ingreso" to true).forEachIndexed { index, (label, value) ->
                    SegmentedButton(
                        selected = isIncome == value,
                        onClick = { if (isIncome != value) { isIncome = value; categoryId = 0 } },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                    ) { Text(label) }
                }
            }
            CurrencyToggle(inUsd) { inUsd = it }
            AmountField(
                amount, { amount = it }, "Monto", Modifier.focusRequester(focus), usd = inUsd, showError = tried,
            )
            if (inUsd) {
                val hint = when {
                    rateEdited && rate == null -> "Escribe una tasa válida, por ejemplo 36.62"
                    rateEdited -> "Tasa escrita por ti"
                    rateFor != date -> "Consultando la tasa oficial…"
                    rateDate.isEmpty() -> "No se pudo consultar. Escribe la tasa."
                    rateDate == date -> "Oficial del Banco Central"
                    else -> "Última guardada, del ${LocalDate.parse(rateDate).fullLabel()}"
                }
                OutlinedTextField(
                    rateText, { rateText = it.take(9); rateEdited = true }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Córdobas por dólar") }, supportingText = { Text(hint) },
                    isError = rate == null && (rateEdited || tried),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (rateEdited) {
                    TextButton({ rateEdited = false; rateFor = "" }) { Text("Usar la tasa oficial") }
                }
                if (amountCents > 0 && rate != null) {
                    Text(
                        if (cordobas != null) "Equivale a ${Money.format(cordobas)}" else "El monto es demasiado grande o pequeño",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (cordobas != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    )
                }
            }
            CategoryChips(
                state.categories.filter { it.isIncome == isIncome && (!it.archived || it.id == original?.categoryId) },
                categoryId, missing = tried && categoryId == 0L,
            ) { categoryId = it }
            OutlinedButton({ pickDate = true }, Modifier.fillMaxWidth()) {
                Icon(Icons.Default.DateRange, null, Modifier.padding(end = 8.dp))
                Text(LocalDate.parse(date).let { if (it == LocalDate.now()) "Hoy, ${it.fullLabel()}" else it.fullLabel() })
            }
            OutlinedTextField(
                note, { note = it.take(200) }, Modifier.fillMaxWidth(), label = { Text("Nota (opcional)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        Button(
            onClick = {
                tried = true
                if (cordobas != null && categoryId != 0L) {
                    saving = true
                    val base = original ?: Movement(amountCents = 0, isIncome = false, categoryId = 0, date = date)
                    vm.saveMovement(
                        base.copy(
                            amountCents = cordobas, usdCents = if (inUsd) amountCents else null,
                            rate = if (inUsd) rate else null, isIncome = isIncome, categoryId = categoryId,
                            date = date, note = note.trim(),
                        ),
                        onSaved = onClose,
                        onFailed = { saving = false },
                    )
                }
            },
            enabled = !saving && (id == 0L || original != null),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        ) { Text("Guardar", Modifier.padding(vertical = 6.dp)) }
    }

    if (pickDate) {
        val picker = rememberDatePickerState(
            LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton({
                    picker.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    pickDate = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text("Cancelar") } },
        ) { DatePicker(picker) }
    }
    if (askDelete) {
        ConfirmDialog("¿Borrar este movimiento?", "No se puede deshacer.", "Borrar", { askDelete = false }) {
            original?.let { vm.deleteMovement(it, onClose) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryChips(categories: List<Category>, selected: Long, missing: Boolean, onSelect: (Long) -> Unit) {
    Column {
        Text(
            if (missing) "Elige una categoría" else "Categoría",
            style = MaterialTheme.typography.titleSmall,
            color = if (missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach {
                FilterChip(selected == it.id, { onSelect(it.id) }, label = { Text(it.name) })
            }
        }
    }
}
