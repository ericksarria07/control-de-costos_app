package com.ericksv.gastos.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ericksv.gastos.R

/**
 * Bienvenida: conectar la cuenta de Google o seguir sin ella. Si la cuenta ya tiene copias,
 * ofrece recuperarlas antes de entrar. Tapa la app y no deja tocar lo que hay debajo.
 */
@Composable
fun WelcomeScreen(vm: AppViewModel) {
    val account by vm.account.collectAsStateWithLifecycle()
    val busy by vm.accountBusy.collectAsStateWithLifecycle()
    val latest by vm.latestCopy.collectAsStateWithLifecycle()
    val local by vm.searchItems.collectAsStateWithLifecycle()
    val pending by vm.pendingRestore.collectAsStateWithLifecycle()
    val signIn = rememberGoogleSignIn(vm)
    val choosing = account.email != null && account.mustChoose
    LaunchedEffect(choosing) { if (choosing) vm.loadLatestCopy() }

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(96.dp).clip(RoundedCornerShape(28.dp)).background(appColors.block)) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
            }
            Text(
                if (choosing) "Encontramos tus datos" else "Mis gastos",
                Modifier.padding(top = 24.dp), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center,
            )
            Text(
                if (choosing) {
                    val date = latest?.let { "La última copia es del ${localDate(it.createdTime).fullLabel()}. " }.orEmpty()
                    "${account.email} ya tiene copias guardadas. ${date}¿Quieres recuperarlas en este teléfono?"
                } else {
                    "Anota tus gastos en córdobas y dólares. Si inicias sesión, la app guarda una copia en tu Google Drive."
                },
                Modifier.padding(top = 12.dp).widthIn(max = 420.dp),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            val wide = Modifier.fillMaxWidth().widthIn(max = 420.dp)
            if (choosing) {
                Button(vm::recoverLatest, wide, enabled = !busy) {
                    Text(if (busy) "Un momento…" else "Recuperar mis datos", Modifier.padding(vertical = 6.dp))
                }
                SecondaryButton(vm::keepPhone, wide.padding(top = 10.dp), enabled = !busy) {
                    val hasData = !local.isNullOrEmpty()
                    Text(if (hasData) "Seguir con lo de este teléfono" else "Empezar de cero", Modifier.padding(vertical = 6.dp))
                }
            } else {
                Button(signIn, wide, enabled = !busy) {
                    Text(if (busy) "Conectando…" else "Continuar con Google", Modifier.padding(vertical = 6.dp))
                }
                SecondaryButton(vm::skipSignIn, wide.padding(top = 10.dp), enabled = !busy) {
                    Text("Usar sin cuenta de Google", Modifier.padding(vertical = 6.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Signature(Modifier.padding(vertical = 20.dp))
        }
    }

    pending?.let {
        ConfirmDialog(
            "¿Recuperar esta copia?",
            "Contiene ${count(it.movements.size, "movimiento", "movimientos")} y ${count(it.recurring.size, "movimiento fijo", "movimientos fijos")}. " +
                "Reemplazará lo que hay ahora en este teléfono.",
            "Recuperar", vm::cancelRestore,
        ) { vm.restore(it) }
    }
}

/** "Creado por Erick Sarria", y opcionalmente la versión debajo. */
@Composable
fun Signature(modifier: Modifier = Modifier, version: String? = null) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Creado por Erick Sarria", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (version != null) {
            Text("Versión $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
