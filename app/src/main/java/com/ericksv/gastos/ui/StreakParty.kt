package com.ericksv.gastos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

/** Meta de la racha a pantalla completa. */
@Composable
fun StreakParty(days: Int, onClose: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    BackHandler(onBack = onClose)
    LightStatusBarText()
    LaunchedEffect(Unit) { haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    // El tamaño no sigue a la letra del teléfono: el número ya es enorme.
    val size = with(LocalDensity.current) { 240.dp.toSp() }

    // El toque se atiende aquí para que no llegue a lo que hay debajo.
    Column(
        Modifier.fillMaxSize().background(appColors.block).pointerInput(Unit) { detectTapGestures {} }
            .safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
        Arrangement.Bottom,
    ) {
        BigAmount("$days", Modifier.fillMaxWidth(), Color.White, MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size))
        Text("días seguidos anotando", Modifier.padding(bottom = 40.dp), style = MaterialTheme.typography.headlineMedium, color = Color.White)
        MainButton(
            onClose, Modifier.fillMaxWidth().heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
        ) { Text("Seguir") }
    }
}
