package com.ericksv.gastos.ui

import com.ericksv.gastos.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ericksv.gastos.domain.Search
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: UiState, vm: AppViewModel, onBack: () -> Unit, onOpen: (Long) -> Unit, onOpenExchange: (Long) -> Unit,
) {
    val all by vm.searchItems.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    // Al volver de editar no se abre otra vez el teclado.
    var focused by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!focused) { focus.requestFocus(); focused = true } }

    val asking = query.isNotBlank() || filter != 0
    val found = remember(all, query, filter) {
        if (!asking) emptyList()
        else all.orEmpty().filter { item ->
            val kind = when (filter) {
                1 -> item.movement?.isIncome == false
                2 -> item.movement?.isIncome == true
                3 -> item.exchange != null
                else -> true
            }
            kind && Search.matches(query, item.text, item.amounts)
        }
    }
    val days = remember(found) { found.groupBy { it.date } }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            title = { Text("Buscar") },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
        )
        AppField(
            query, { query = it.take(80) }, Modifier.padding(horizontal = 20.dp), fieldModifier = Modifier.focusRequester(focus),
            placeholder = "Nota, categoría o monto",
            trailingIcon = {
                if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Default.Clear, "Borrar búsqueda") }
            },
        )
        val filters = listOf(Option("Todos", Icons.Default.Menu)) + typeOptions().map { it.copy(label = it.label + "s") }
        Choice(filters, filter, Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { filter = it }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (found.isEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        if (!asking) EmptyNote("Busca en todos los meses", "Por ejemplo: comida, taxi o 450.", R.drawable.ilustracion_vacio_lupa)
                        else if (all != null) EmptyNote("Sin resultados", "Prueba con otra palabra o cambia el filtro.", R.drawable.ilustracion_vacio_lupa)
                    }
                }
            } else {
                item { Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) { Totals(found, state) } }
            }
            days.forEach { (date, items) ->
                item(key = date) { SectionTitle(LocalDate.parse(date).fullLabel()) }
                items(items, key = { it.movement?.let { m -> "m${m.id}" } ?: "c${it.exchange?.id}" }) { item ->
                    item.movement?.let { MovementRow(it, state) { onOpen(it.id) } }
                    item.exchange?.let { ExchangeRow(it) { onOpenExchange(it.id) } }
                }
            }
        }
    }
}

@Composable
private fun Totals(found: List<SearchItem>, state: UiState) {
    val movements = found.mapNotNull { it.movement }
    val spent = movements.filter { !it.isIncome }.sumOf { it.amountCents }
    val income = movements.filter { it.isIncome }.sumOf { it.amountCents }
    val sums = listOfNotNull(
        if (spent > 0) "${state.money(spent)} en gastos" else null,
        if (income > 0) "${state.money(income)} en ingresos" else null,
    )
    val count = if (found.size == 1) "1 resultado" else "${found.size} resultados"
    Detail(if (sums.isEmpty()) count else "$count: ${sums.joinToString(" y ")}")
}
