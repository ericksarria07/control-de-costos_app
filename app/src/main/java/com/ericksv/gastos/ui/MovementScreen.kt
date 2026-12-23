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
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.R
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.data.Movement
import com.ericksv.gastos.domain.EntryDate
import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Gasto, ingreso y cambio, en ese orden. */
@Composable
fun typeOptions() = listOf(
    Option("Gasto", ImageVector.vectorResource(R.drawable.ic_out)),
    Option("Ingreso", ImageVector.vectorResource(R.drawable.ic_in)),
    Option("Cambio", ImageVector.vectorResource(R.drawable.ic_exchange)),
)

/** Anotar algo nuevo: gasto, ingreso o cambio de moneda. Al pasar de uno a otro se conserva lo escrito en cada uno. */
@Composable
fun AddScreen(state: UiState, vm: AppViewModel, onClose: () -> Unit) {
    var type by rememberSaveable { mutableIntStateOf(0) }
    val types = typeOptions()
    // Fuera de los formularios, para que la cápsula termine su recorrido al pasar de uno a otro.
    val motion = rememberChoiceMotion(types.size, type)
    val toggle = @Composable { Choice(types, type, motion = motion) { type = it } }
    rememberSaveableStateHolder().SaveableStateProvider(type == 2) {
        if (type == 2) ExchangeScreen(0, vm, onClose, toggle)
        else MovementScreen(0, state, vm, onClose, type == 1, toggle)
    }
}

/** Al editar no se indica [newIsIncome]: el tipo sale del movimiento. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementScreen(
    id: Long, state: UiState, vm: AppViewModel, onClose: () -> Unit,
    newIsIncome: Boolean? = null, typeToggle: (@Composable () -> Unit)? = null,
) {
    var original by remember { mutableStateOf<Movement?>(null) }
    var ready by rememberSaveable { mutableStateOf(id == 0L) }
    var savedIsIncome by rememberSaveable { mutableStateOf(false) }
    val isIncome = newIsIncome ?: savedIsIncome
    var amount by rememberSaveable { mutableStateOf("") }
    var pickedCategory by rememberSaveable { mutableStateOf(0L) }
    // Una categoría de gasto no sirve para un ingreso, ni al revés.
    val categoryId = pickedCategory.takeIf { id -> state.categories.any { it.id == id && it.isIncome == isIncome } } ?: 0L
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
    var askDelete by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(id) {
        if (id != 0L) {
            val item = vm.movement(id) ?: return@LaunchedEffect onClose()
            original = item
            if (!ready) {
                savedIsIncome = item.isIncome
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
                pickedCategory = item.categoryId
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
            HeroAmountField(amount, { amount = it }, inUsd, Modifier.focusRequester(focus), showError = tried)
            if (typeToggle != null) typeToggle()
            else Choice(typeOptions().take(2), if (isIncome) 1 else 0) { savedIsIncome = it == 1 }
            CurrencyToggle(inUsd) { inUsd = it }
            if (inUsd) {
                val hint = when {
                    rateEdited && rate == null -> "Escribe una tasa válida, por ejemplo 36.62"
                    rateEdited -> "Tasa escrita por ti"
                    rateFor != date -> "Consultando la tasa oficial…"
                    rateDate.isEmpty() -> "No se pudo consultar. Escribe la tasa."
                    rateDate == date -> "Oficial del Banco Central"
                    else -> "Última guardada, del ${LocalDate.parse(rateDate).fullLabel()}"
                }
                AppField(
                    rateText, { rateText = it.take(9); rateEdited = true },
                    label = "Córdobas por dólar", supportingText = hint,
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
            ) { pickedCategory = it }
            DateField(date) { date = it }
            AppField(
                note, { note = it.take(200) }, singleLine = false, label = "Nota (opcional)",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        Button(
            onClick = {
                tried = true
                if (cordobas != null && categoryId != 0L && dateAllowed(date)) {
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
                FilterChip(
                    selected == it.id, { onSelect(it.id) }, label = { Text(it.name) }, shape = CircleShape,
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true, selected = selected == it.id,
                        borderColor = MaterialTheme.colorScheme.outlineVariant, selectedBorderColor = Color.Transparent,
                    ),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = appColors.capsule, selectedLabelColor = appColors.onCapsule,
                    ),
                )
            }
        }
    }
}

fun dateAllowed(date: String) = EntryDate.isAllowed(LocalDate.parse(date), LocalDate.now())

private fun utcDate(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** Solo deja elegir hoy o un día que ya pasó. */
@OptIn(ExperimentalMaterial3Api::class)
private object UntilToday : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long) = EntryDate.isAllowed(utcDate(utcTimeMillis), LocalDate.now())
    override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(date: String, onChange: (String) -> Unit) {
    var pickDate by rememberSaveable { mutableStateOf(false) }
    SecondaryButton({ pickDate = true }, Modifier.fillMaxWidth()) {
        Icon(Icons.Default.DateRange, null, Modifier.padding(end = 8.dp))
        Text(LocalDate.parse(date).let { if (it == LocalDate.now()) "Hoy, ${it.fullLabel()}" else it.fullLabel() })
    }
    // Solo puede pasar con algo anotado antes de esta regla.
    if (!dateAllowed(date)) {
        Text(
            "Esa fecha aún no llega. Elige hoy o un día anterior.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (pickDate) {
        val picker = rememberDatePickerState(
            LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = 2000..maxOf(LocalDate.now().year, LocalDate.parse(date).year), selectableDates = UntilToday,
        )
        val colors = DatePickerDefaults.colors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            headlineContentColor = MaterialTheme.colorScheme.onSurface,
            selectedDayContainerColor = appColors.block, selectedDayContentColor = Color.White,
            todayDateBorderColor = appColors.yours, todayContentColor = appColors.yours,
            selectedYearContainerColor = appColors.block, selectedYearContentColor = Color.White,
            currentYearContentColor = appColors.yours,
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                DialogButton("Aceptar", {
                    picker.selectedDateMillis?.let { onChange(utcDate(it).toString()) }
                    pickDate = false
                }, enabled = picker.selectedDateMillis?.let(UntilToday::isSelectableDate) == true)
            },
            dismissButton = { DialogTextButton("Cancelar", { pickDate = false }) },
            shape = RoundedCornerShape(28.dp), tonalElevation = 0.dp, colors = colors,
        ) { DatePicker(picker, colors = colors) }
    }
}
