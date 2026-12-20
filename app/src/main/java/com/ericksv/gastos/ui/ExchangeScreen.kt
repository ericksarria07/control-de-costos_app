package com.ericksv.gastos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.data.CurrencyExchange
import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import java.time.LocalDate
import kotlin.math.abs

private val directions = listOf(Option("Doy dólares", symbol = "US$"), Option("Doy córdobas", symbol = "C$"))

/** Cambio entre dólares y córdobas. [typeToggle] permite pasar a gasto o ingreso; null al editar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExchangeScreen(id: Long, vm: AppViewModel, onClose: () -> Unit, typeToggle: (@Composable () -> Unit)? = null) {
    var original by remember { mutableStateOf<CurrencyExchange?>(null) }
    var ready by rememberSaveable { mutableStateOf(id == 0L) }
    var toCordobas by rememberSaveable { mutableStateOf(true) }
    var given by rememberSaveable { mutableStateOf("") }
    var received by rememberSaveable { mutableStateOf("") }
    // Mientras no se escriba a mano, lo recibido sigue a la tasa oficial.
    var receivedEdited by rememberSaveable { mutableStateOf(false) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var note by rememberSaveable { mutableStateOf("") }
    var official by rememberSaveable { mutableStateOf<Long?>(null) }
    var officialFor by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var askDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id != 0L) {
            val item = vm.exchange(id) ?: return@LaunchedEffect onClose()
            original = item
            if (!ready) {
                toCordobas = item.toCordobas
                given = Money.toInput(if (item.toCordobas) item.usdCents else item.cordobaCents)
                received = Money.toInput(if (item.toCordobas) item.cordobaCents else item.usdCents)
                receivedEdited = true
                date = item.date
                note = item.note
                ready = true
            }
        }
    }
    LaunchedEffect(date) {
        if (officialFor != date) {
            official = vm.officialRate(LocalDate.parse(date))?.value
            officialFor = date
        }
    }

    val givenCents = Money.parse(given)?.takeIf { it > 0 }
    val suggested = official?.let { rate ->
        givenCents?.let { if (toCordobas) Exchange.toCordobas(it, rate) else Exchange.toDollars(it, rate) }
    }
    val receivedText = if (receivedEdited) received else suggested?.let(Money::toInput).orEmpty()
    val receivedCents = Money.parse(receivedText)?.takeIf { it > 0 }
    val usd = if (toCordobas) givenCents else receivedCents
    val cordobas = if (toCordobas) receivedCents else givenCents
    val rate = if (usd != null && cordobas != null) Exchange.effectiveRate(usd, cordobas) else null

    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            title = { Text(if (id == 0L) "Anotar" else "Editar cambio") },
            navigationIcon = { IconButton(onClose) { Icon(Icons.Default.Close, "Cerrar") } },
            actions = {
                if (original != null) IconButton({ askDelete = true }) { Icon(Icons.Default.Delete, "Borrar cambio") }
            },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HeroAmountField(given, { given = it }, usd = toCordobas, showError = tried, label = "Entregas")
            typeToggle?.invoke()
            Choice(directions, if (toCordobas) 0 else 1) {
                toCordobas = it == 0
                // Los montos escritos eran de la otra moneda.
                receivedEdited = false
            }
            AmountField(
                receivedText, { received = it; receivedEdited = true }, "Recibes", usd = !toCordobas, showError = tried,
            )
            if (receivedEdited && suggested != null && receivedCents != suggested) {
                TextButton({ receivedEdited = false }) { Text("Usar la tasa oficial") }
            }
            // Con el monto sugerido, cualquier diferencia sería solo redondeo.
            ExchangeSummary(usd, cordobas, rate, official.takeIf { receivedCents != suggested }, toCordobas)
            DateField(date) { date = it }
            OutlinedTextField(
                note, { note = it.take(200) }, Modifier.fillMaxWidth(), label = { Text("Nota (opcional)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        Button(
            onClick = {
                tried = true
                if (usd != null && cordobas != null && rate != null) {
                    saving = true
                    vm.saveExchange(
                        CurrencyExchange(original?.id ?: 0, date, usd, cordobas, toCordobas, note.trim()),
                        onSaved = onClose, onFailed = { saving = false },
                    )
                }
            },
            enabled = !saving && (id == 0L || original != null),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        ) { Text("Guardar", Modifier.padding(vertical = 6.dp)) }
    }
    if (askDelete) {
        ConfirmDialog("¿Borrar este cambio?", "No se puede deshacer.", "Borrar", { askDelete = false }) {
            original?.let { vm.deleteExchange(it, onClose) }
        }
    }
}

@Composable
private fun ExchangeSummary(usd: Long?, cordobas: Long?, rate: Long?, official: Long?, toCordobas: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (usd != null && cordobas != null) {
            Text(
                if (rate != null) "Te sale a ${Exchange.format(rate)} por dólar" else "Revisa los montos: la tasa no es posible",
                style = MaterialTheme.typography.titleMedium,
                color = if (rate != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
            )
            val fair = official?.let { Exchange.toCordobas(usd, it) }
            // A favor: recibir más córdobas, o entregar menos.
            val gain = fair?.let { if (toCordobas) cordobas - it else it - cordobas }
            if (rate != null && gain != null && gain != 0L) {
                Detail("${Money.format(abs(gain))} ${if (gain > 0) "a tu favor" else "en contra"} frente a la tasa oficial")
            }
        }
        Detail("No cuenta como gasto ni ingreso: solo pasa dinero de una moneda a la otra.")
    }
}
