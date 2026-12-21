package com.ericksv.gastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow

/** Bloqueo con huella. Lo ofrece la actividad, porque Android solo muestra la ventana de huella desde ella. */
interface LockControl {
    enum class Availability { READY, NO_SCREEN_LOCK, OLD_ANDROID }

    val locked: StateFlow<Boolean>
    fun availability(): Availability
    fun unlock()
    /** Pide la huella antes de activar el bloqueo, para comprobar que funciona. */
    fun confirm(onConfirmed: () -> Unit)
}

val LocalLockControl = staticCompositionLocalOf<LockControl?> { null }

/** Tapa toda la app mientras esté bloqueada. No deja tocar nada de lo que hay debajo. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .safeDrawingPadding().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Lock, null, Modifier.size(40.dp), tint = appColors.yours)
        Text("Mis gastos está bloqueada", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            "Usa tu huella, tu rostro o el bloqueo de pantalla para ver tus números.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onUnlock) { Text("Desbloquear", Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) }
    }
}
