package com.ericksv.gastos.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ericksv.gastos.data.Category
import java.time.LocalDate
import java.util.Currency
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: UiState, vm: AppViewModel, onBack: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val pending by vm.pendingRestore.collectAsStateWithLifecycle()
    var pickCurrency by rememberSaveable { mutableStateOf(false) }
    // -1: cerrado, 0: nueva, otro: id que se edita
    var editing by rememberSaveable { mutableStateOf(-1L) }
    var newIsIncome by rememberSaveable { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        uri?.let { vm.export(resolver, it) }
    }
    val open = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let { vm.readBackup(resolver, it) } }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Ajustes") },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
        )
        LazyColumn(Modifier.weight(1f)) {
            item {
                SectionTitle("Moneda")
                SettingRow(currencyLabel(state.currency), "Cambia el símbolo, no convierte los montos") { pickCurrency = true }
                SectionTitle("Copia de seguridad")
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tus datos solo están en este teléfono. Guarda una copia de vez en cuando: si lo pierdes o " +
                            "desinstalas la app, es la única forma de recuperarlos. El archivo no lleva contraseña.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button({ export.launch("gastos-copia-${LocalDate.now()}.json") }) { Text("Guardar una copia") }
                    OutlinedButton({ open.launch(arrayOf("*/*")) }) { Text("Restaurar una copia") }
                }
            }
            listOf("Categorías de gasto" to false, "Categorías de ingreso" to true).forEach { (title, income) ->
                item { SectionTitle(title) }
                items(state.categories.filter { it.isIncome == income && !it.archived }, key = { it.id }) {
                    SettingRow(it.name) { editing = it.id }
                }
                item {
                    TextButton({ newIsIncome = income; editing = 0 }, Modifier.padding(horizontal = 8.dp)) {
                        Text("Agregar categoría")
                    }
                }
            }
        }
    }

    val current = state.categories.firstOrNull { it.id == editing && !it.archived }
    if (editing == 0L || current != null) {
        CategoryDialog(state, current, current?.isIncome ?: newIsIncome, { editing = -1 }, vm::saveCategory, vm::removeCategory)
    }
    if (pickCurrency) CurrencyDialog(state.currency, { pickCurrency = false }, vm::setCurrency)
    pending?.let {
        ConfirmDialog(
            "¿Restaurar esta copia?",
            "Contiene ${it.movements.size} movimientos y ${it.recurring.size} gastos fijos. " +
                "Reemplazará todo lo que hay ahora en la app.",
            "Reemplazar todo", vm::cancelRestore,
        ) { vm.restore(it) }
    }
}

@Composable
private fun SettingRow(title: String, detail: String? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CategoryDialog(
    state: UiState, item: Category?, income: Boolean, onDismiss: () -> Unit,
    onSave: (Category) -> Unit, onRemove: (Category) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(item?.name.orEmpty()) }
    val siblings = state.categories.filter { it.isIncome == income && !it.archived && it.id != item?.id }
    val repeated = siblings.any { it.name.equals(name.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Nueva categoría" else "Editar categoría") },
        text = {
            Column {
                OutlinedTextField(
                    name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nombre") },
                    isError = repeated, supportingText = if (repeated) ({ Text("Ya existe una con ese nombre") }) else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                // Siempre debe quedar al menos una de cada tipo.
                if (item != null && siblings.isNotEmpty()) {
                    TextButton({ onRemove(item); onDismiss() }) {
                        Text("Quitar categoría", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                { onSave((item ?: Category(name = "", isIncome = income)).copy(name = name.trim())); onDismiss() },
                enabled = name.isNotBlank() && !repeated,
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

private val spanish: Locale = Locale.forLanguageTag("es")

private fun currencyLabel(code: String): String {
    val name = runCatching { Currency.getInstance(code).getDisplayName(spanish) }.getOrDefault(code)
    return "${name.replaceFirstChar { it.titlecase(spanish) }} ($code)"
}

@Composable
private fun CurrencyDialog(selected: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val all = remember {
        Currency.getAvailableCurrencies().map { it.currencyCode to currencyLabel(it.currencyCode) }.sortedBy { it.second }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Moneda") },
        text = {
            Column {
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Buscar") }, supportingText = { Text("Actual: ${currencyLabel(selected)}") },
                )
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(all.filter { it.second.contains(query.trim(), ignoreCase = true) }, key = { it.first }) { (code, label) ->
                        Row(Modifier.fillMaxWidth().clickable { onSelect(code); onDismiss() }.padding(vertical = 14.dp)) {
                            Text(label)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Cerrar") } },
    )
}
