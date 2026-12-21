package com.ericksv.gastos.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ericksv.gastos.data.CopyProblem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

fun localDate(instant: String): LocalDate = local(instant).toLocalDate()
private fun local(instant: String): ZonedDateTime = Instant.parse(instant).atZone(ZoneId.systemDefault())

/** "Hoy, 3:05 p. m." */
private fun moment(instant: String): String = local(instant).let {
    "${it.toLocalDate().dayLabel()}, ${(it.hour + 11) % 12 + 1}:${"%02d".format(it.minute)} ${if (it.hour < 12) "a. m." else "p. m."}"
}

fun CopyProblem.message() = when (this) {
    CopyProblem.WAITING -> "No hay conexión con Google. Inténtalo más tarde."
    CopyProblem.SIGN_IN -> "Google pide que vuelvas a iniciar sesión."
    CopyProblem.FULL -> "Tu Google Drive está lleno. Libera espacio para seguir guardando copias."
    CopyProblem.SETUP -> "Falta registrar esta app en Google."
    CopyProblem.OTHER -> "Google no aceptó la copia. Inténtalo más tarde."
}

/** Abre la ventana de Google para elegir cuenta y dar permiso. */
@Composable
fun rememberGoogleSignIn(vm: AppViewModel): () -> Unit {
    val window = rememberLauncherForActivityResult(StartIntentSenderForResult()) { vm.signInAnswered(it.data) }
    return { vm.signIn { window.launch(IntentSenderRequest.Builder(it).build()) } }
}

/** Copias en la cuenta de Google: iniciar sesión, guardar, recuperar y cerrar sesión. */
@Composable
fun AccountSection(vm: AppViewModel) {
    val account by vm.account.collectAsStateWithLifecycle()
    val busy by vm.accountBusy.collectAsStateWithLifecycle()
    val copies by vm.accountList.collectAsStateWithLifecycle()
    val signIn = rememberGoogleSignIn(vm)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val email = account.email
        Text(email ?: "Guarda tus datos en tu cuenta", style = MaterialTheme.typography.titleMedium)
        if (email == null) {
            Gray(
                "Inicia sesión y la app guardará una copia en tu Google Drive cada vez que anotes algo. Si cambias de teléfono, " +
                    "la recuperas. La app solo ve su propia carpeta; Google protege la copia, pero no lleva una contraseña aparte.",
            )
            Button(signIn, enabled = !busy) { Text(if (busy) "Conectando…" else "Iniciar sesión con Google") }
        } else {
            val problem = account.problem
            when {
                account.mustChoose -> Gray(
                    "Esta cuenta ya tiene copias. Elige si quieres recuperar una o seguir con lo que hay en este teléfono. " +
                        "Hasta entonces no se guarda nada en la cuenta.",
                )
                else -> Gray(account.savedAt?.let { "Última copia: ${moment(it).replaceFirstChar(Char::lowercase)}" } ?: "Todavía sin copias")
            }
            if (problem != null) {
                Text(
                    if (problem == CopyProblem.WAITING) "La última copia no se pudo subir. Se intentará de nuevo sola." else problem.message(),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                )
            }
            when {
                problem == CopyProblem.SIGN_IN -> Button(signIn, enabled = !busy) { Text("Iniciar sesión de nuevo") }
                account.mustChoose -> Button(vm::openAccountList, enabled = !busy) { Text("Recuperar una copia") }
                else -> Button(vm::saveToAccount, enabled = !busy) { Text(if (busy) "Un momento…" else "Guardar ahora") }
            }
            if (account.mustChoose) SecondaryButton(vm::keepPhone, enabled = !busy) { Text("Seguir con este teléfono") }
            else SecondaryButton(vm::openAccountList, enabled = !busy) { Text("Recuperar una copia") }
            SecondaryButton(vm::signOut, enabled = !busy) { Text("Cerrar sesión") }
        }
    }

    copies?.let { list ->
        AlertDialog(
            onDismissRequest = vm::closeAccountList,
            title = { Text("¿Qué copia quieres recuperar?") },
            text = {
                LazyColumn {
                    items(list, key = { it.id }) {
                        Text(
                            moment(it.createdTime),
                            Modifier.fillMaxWidth().clickable { vm.readFromAccount(it) }.padding(vertical = 14.dp),
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            confirmButton = { TextButton(vm::closeAccountList) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Gray(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
