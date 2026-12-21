package com.ericksv.gastos.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ericksv.gastos.data.ReminderWorker
import com.ericksv.gastos.domain.Reminder
import java.time.LocalTime

/** Recordatorio diario y bloqueo con huella. Todo empieza apagado. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSection(vm: AppViewModel) {
    val context = LocalContext.current
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val lock = LocalLockControl.current
    var allowed by rememberSaveable { mutableStateOf(ReminderWorker.canNotify(context)) }
    // Se revisa al volver, por si la persona cambió el permiso en los ajustes del teléfono.
    LifecycleResumeEffect(Unit) { allowed = ReminderWorker.canNotify(context); onPauseOrDispose {} }
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        allowed = granted
        refused = !granted
        if (granted) vm.setPreferences { it.copy(reminder = true) }
    }
    var picking by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SwitchRow("Recordatorio diario", preferences.reminder) { on ->
            when {
                !on -> vm.setPreferences { it.copy(reminder = false) }
                allowed -> vm.setPreferences { it.copy(reminder = true) }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> openNotificationSettings(context)
            }
        }
        Gray("Te avisa a las ${Reminder.label(preferences.reminderTime)} si ese día no anotaste nada.")
        if (preferences.reminder) TextButton({ picking = true }) { Text("Cambiar la hora") }
        if (!allowed && (preferences.reminder || refused)) {
            Text(
                "Android no permite que la app muestre avisos. Actívalos en los ajustes del teléfono.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            )
            SecondaryButton({ openNotificationSettings(context) }) { Text("Abrir ajustes de avisos") }
        }

        val availability = lock?.availability()
        val ready = availability == LockControl.Availability.READY
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SwitchRow("Bloquear con huella", preferences.lock && ready, enabled = ready) { on ->
                if (on) lock?.confirm { vm.setPreferences { it.copy(lock = true) } }
                else vm.setPreferences { it.copy(lock = false) }
            }
            Gray(
                when (availability) {
                    LockControl.Availability.READY ->
                        "Pide tu huella, tu rostro o el bloqueo de pantalla al abrir la app y al volver después de " +
                            "2 minutos. El widget deja de mostrar montos."
                    LockControl.Availability.OLD_ANDROID -> "Necesita Android 9 o posterior."
                    else -> "Primero configura un bloqueo de pantalla en el teléfono: huella, PIN o patrón."
                },
            )
        }
    }

    if (picking) {
        val time = rememberTimePickerState(preferences.reminderTime.hour, preferences.reminderTime.minute, is24Hour = false)
        AppDialog(
            onDismissRequest = { picking = false },
            title = { Text("Hora del recordatorio") },
            text = {
                TimePicker(
                    time,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = appColors.panel, selectorColor = appColors.block,
                        clockDialSelectedContentColor = androidx.compose.ui.graphics.Color.White,
                        periodSelectorSelectedContainerColor = appColors.capsule,
                        periodSelectorSelectedContentColor = appColors.onCapsule,
                        timeSelectorSelectedContainerColor = appColors.capsule,
                        timeSelectorSelectedContentColor = appColors.onCapsule,
                        timeSelectorUnselectedContainerColor = appColors.panel,
                    ),
                )
            },
            confirmButton = {
                DialogButton("Guardar", {
                    vm.setPreferences { it.copy(reminderTime = LocalTime.of(time.hour, time.minute)) }
                    picking = false
                })
            },
            dismissButton = { DialogTextButton("Cancelar", { picking = false }) },
        )
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Switch(
            checked, null, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = appColors.block, checkedThumbColor = androidx.compose.ui.graphics.Color.White),
        )
    }
}

@Composable
private fun Gray(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

private fun openNotificationSettings(context: android.content.Context) {
    context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
}
