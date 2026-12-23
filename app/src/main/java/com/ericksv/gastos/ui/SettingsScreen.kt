package com.ericksv.gastos.ui

import androidx.compose.ui.Alignment
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import com.ericksv.gastos.domain.CategoryIcons
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: UiState, vm: AppViewModel, onBack: () -> Unit, onLimits: () -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val copy by vm.copy.collectAsStateWithLifecycle()
    val pending by vm.pendingRestore.collectAsStateWithLifecycle()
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
            // Un elemento por sección: así se dibuja primero lo que se ve y el resto al bajar.
            item {
                SectionTitle("Tasa del dólar")
                Text(
                    "Es la oficial del Banco Central de Nicaragua. Para consultarla no se envía ninguno de " +
                        "tus movimientos.",
                    Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                SectionTitle("Recordatorio y seguridad")
                ReminderSection(vm)
            }
            item {
                SectionTitle("Presupuestos")
                SettingRow("Límites mensuales", onClick = onLimits)
            }
            item {
                SectionTitle("Copia de seguridad")
                Column(Modifier.padding(horizontal = 20.dp)) { AccountSection(vm) }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        copy.last?.let { "Copia de Android: ${it.dayLabel().replaceFirstChar(Char::lowercase)}" }
                            ?: "Copia de Android: todavía ninguna",
                        Modifier.padding(top = 20.dp), style = MaterialTheme.typography.titleMedium,
                    )
                    Explanation(
                        "Es un respaldo aparte, aunque no inicies sesión. Android guarda tus datos cifrados más o menos una " +
                            "vez al día y vuelven solos al reinstalar la app. El teléfono necesita bloqueo de pantalla y la " +
                            "copia de Google activada.",
                    )
                    SecondaryButton({ openBackupSettings(context) }) { Text("Revisar en el teléfono") }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Copia en un archivo", Modifier.padding(top = 20.dp), style = MaterialTheme.typography.titleMedium)
                    Explanation("La guardas tú donde quieras. El archivo no lleva contraseña.")
                    SecondaryButton({ export.launch("gastos-copia-${LocalDate.now()}.json") }) { Text("Guardar una copia") }
                    SecondaryButton({ open.launch(arrayOf("*/*")) }) { Text("Restaurar una copia") }
                }
            }
            listOf("Categorías de gasto" to false, "Categorías de ingreso" to true).forEach { (title, income) ->
                item { SectionTitle(title) }
                items(state.categories.filter { it.isIncome == income && !it.archived }, key = { it.id }) {
                    SettingRow(it.name, state.icons[it.id]) { editing = it.id }
                }
                item {
                    TextButton({ newIsIncome = income; editing = 0 }, Modifier.padding(horizontal = 8.dp)) {
                        Text("Agregar categoría")
                    }
                }
            }
            item {
                val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                Signature(Modifier.padding(top = 36.dp, bottom = 28.dp), version = version)
            }
        }
    }

    val current = state.categories.firstOrNull { it.id == editing && !it.archived }
    if (editing == 0L || current != null) {
        CategoryDialog(state, current, current?.isIncome ?: newIsIncome, { editing = -1 }, vm::saveCategory, vm::removeCategory)
    }
    pending?.let {
        ConfirmDialog(
            "¿Restaurar esta copia?",
            "Contiene ${count(it.movements.size, "movimiento", "movimientos")} y ${count(it.recurring.size, "movimiento fijo", "movimientos fijos")}. " +
                "Reemplazará todo lo que hay ahora en la app.",
            "Reemplazar todo", vm::cancelRestore,
        ) { vm.restore(it) }
    }
}

@Composable
private fun Explanation(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Abre la pantalla de copias de Google; si el teléfono no la ofrece, los ajustes generales. */
private fun openBackupSettings(context: Context) {
    for (action in listOf("com.google.android.gms.backup.ACTION_BACKUP_SETTINGS", Settings.ACTION_SETTINGS)) {
        try {
            return context.startActivity(Intent(action))
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
}

@Composable
private fun SettingRow(title: String, icon: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = if (icon != null) 10.dp else 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) CategoryIcon(icon, size = 36.dp)
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CategoryDialog(
    state: UiState, item: Category?, income: Boolean, onDismiss: () -> Unit,
    onSave: (Category) -> Unit, onRemove: (Category) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(item?.name.orEmpty()) }
    var chosen by rememberSaveable { mutableStateOf(item?.icon.orEmpty()) }
    // Mientras no se elija uno, el icono sigue al nombre.
    val icon = CategoryIcons.of(name, chosen, income)
    val siblings = state.categories.filter { it.isIncome == income && !it.archived && it.id != item?.id }
    val repeated = siblings.any { it.name.equals(name.trim(), ignoreCase = true) }
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Nueva categoría" else "Editar categoría") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppField(
                    name, { name = it.take(40) }, label = "Nombre",
                    isError = repeated, supportingText = if (repeated) "Ya existe una con ese nombre" else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Text("Icono", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryIcons.all.forEach { key ->
                        val selected = key == icon
                        CategoryIcon(
                            key,
                            Modifier.clip(CircleShape).selectable(selected, role = Role.RadioButton) { chosen = key }
                                .semantics { contentDescription = "Icono $key" },
                            size = 44.dp,
                            background = if (selected) appColors.capsule else appColors.panel,
                            tint = if (selected) appColors.onCapsule else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // Siempre debe quedar al menos una de cada tipo.
                if (item != null && siblings.isNotEmpty()) {
                    TextButton({ onRemove(item); onDismiss() }) {
                        Text("Quitar categoría", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            DialogButton(
                "Guardar", { onSave((item ?: Category(name = "", isIncome = income)).copy(name = name.trim(), icon = chosen)); onDismiss() },
                enabled = name.isNotBlank() && !repeated,
            )
        },
        dismissButton = { DialogTextButton("Cancelar", onDismiss) },
    )
}
