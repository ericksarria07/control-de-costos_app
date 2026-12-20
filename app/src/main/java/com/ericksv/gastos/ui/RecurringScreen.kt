package com.ericksv.gastos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.ericksv.gastos.data.Recurring
import com.ericksv.gastos.domain.Money
import java.time.YearMonth

@Composable
fun RecurringScreen(
    state: UiState, onSave: (Recurring) -> Unit, onDelete: (Recurring) -> Unit, onActive: (Recurring, Boolean) -> Unit,
) {
    if (!state.loaded) return
    // -1: cerrado, 0: nuevo, otro: id que se edita
    var editing by rememberSaveable { mutableStateOf(-1L) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 17.dp, bottom = LocalBarSpace.current)) {
        item {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Gastos fijos", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Pagos que se repiten cada mes. Se anotan solos cuando abres la app a partir del día indicado.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
                Button({ editing = 0 }, Modifier.padding(vertical = 8.dp)) { Text("Agregar gasto fijo") }
                if (state.recurring.isEmpty()) EmptyNote("Aún no tienes ninguno", "Por ejemplo: renta, internet o gimnasio.")
            }
        }
        items(state.recurring, key = { it.id }) { item ->
            Row(
                Modifier.fillMaxWidth().clickable { editing = item.id }.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${Money.format(item.amountCents, item.inUsd)}, día ${item.day}" + if (item.active) "" else ". En pausa",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(item.active, { onActive(item, it) }, Modifier.semantics { contentDescription = "${item.name} activo" })
            }
        }
    }
    val current = state.recurring.firstOrNull { it.id == editing }
    if (editing == 0L || current != null) {
        RecurringDialog(state, current, { editing = -1 }, onSave, onDelete)
    }
}

@Composable
private fun RecurringDialog(
    state: UiState, item: Recurring?, onDismiss: () -> Unit, onSave: (Recurring) -> Unit, onDelete: (Recurring) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(item?.name.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(item?.let { Money.toInput(it.amountCents) }.orEmpty()) }
    var day by rememberSaveable { mutableStateOf(item?.day?.toString().orEmpty()) }
    var categoryId by rememberSaveable { mutableStateOf(item?.categoryId ?: 0L) }
    var inUsd by rememberSaveable { mutableStateOf(item?.inUsd ?: false) }
    var thisMonth by rememberSaveable { mutableStateOf(true) }
    var askDelete by rememberSaveable { mutableStateOf(false) }
    val cents = Money.parse(amount) ?: 0
    val dayNumber = day.toIntOrNull()?.takeIf { it in 1..31 }

    if (askDelete && item != null) {
        ConfirmDialog(
            "¿Borrar ${item.name}?", "Dejará de anotarse. Lo que ya está anotado se conserva.", "Borrar",
            onDismiss = { askDelete = false },
        ) { onDelete(item); onDismiss() }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        // El formulario es largo: se reduce y se desplaza para que el teclado no tape los botones.
        modifier = Modifier.safeDrawingPadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = { Text(if (item == null) "Nuevo gasto fijo" else "Editar gasto fijo") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    name, { name = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nombre") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                CurrencyToggle(inUsd) { inUsd = it }
                AmountField(amount, { amount = it }, "Monto", usd = inUsd)
                if (inUsd) {
                    Text(
                        "Se convierte con la tasa oficial del día del pago.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    day, { day = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Día del mes") }, isError = day.isNotEmpty() && dayNumber == null,
                    supportingText = { Text("Del 1 al 31. En meses cortos se usa el último día.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                CategoryChips(
                    state.categories.filter { !it.isIncome && (!it.archived || it.id == item?.categoryId) },
                    categoryId, missing = false,
                ) { categoryId = it }
                if (item == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Incluir este mes")
                            Text(
                                "Desactívalo si ya lo anotaste a mano.", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(thisMonth, { thisMonth = it }, Modifier.semantics { contentDescription = "Incluir este mes" })
                    }
                } else {
                    TextButton({ askDelete = true }) { Text("Borrar gasto fijo", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && cents > 0 && dayNumber != null && categoryId != 0L,
                onClick = {
                    val first = YearMonth.now().plusMonths(if (thisMonth) 0 else 1).toString()
                    val base = item ?: Recurring(name = "", amountCents = 0, categoryId = 0, day = 1, firstMonth = first)
                    onSave(
                        base.copy(
                            name = name.trim(), amountCents = cents, day = dayNumber ?: 1,
                            categoryId = categoryId, inUsd = inUsd,
                        ),
                    )
                    onDismiss()
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
