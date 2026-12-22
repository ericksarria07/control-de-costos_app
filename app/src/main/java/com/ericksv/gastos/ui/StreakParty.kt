package com.ericksv.gastos.ui

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Justo encima del número: queda lleno, pero al salpicar la ola lo descubre. */
private const val BRIM = 0.9f

/** Meta de la racha a pantalla completa: el número se llena con la misma agua del saldo. Al tocarlo, salpica. */
@Composable
fun StreakParty(days: Int, onClose: () -> Unit) {
    val animated = remember { ValueAnimator.areAnimatorsEnabled() }
    val water = remember { Water(0f) }
    val haptics = LocalHapticFeedback.current
    BackHandler(onBack = onClose)
    LightStatusBarText()
    LaunchedEffect(Unit) {
        // Espera a que la pantalla termine de subir.
        if (animated) delay(420)
        // Sube en tres oleadas, cada una con su toque.
        if (animated) for (level in listOf(0.36f, 0.62f)) {
            water.change { fillTo(level) }
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            delay(620)
        }
        water.change { fillTo(BRIM); if (!animated) settle() }
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    if (animated) {
        LaunchedEffect(water.moving) { if (water.moving) water.run() }
        LeanEffect(water::lean)
    }
    val path = remember { Path() }
    // El tamaño no sigue a la letra del teléfono: el número ya es enorme.
    val size = with(LocalDensity.current) { 260.dp.toSp() }
    val style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size, textAlign = TextAlign.Center)

    // El toque se atiende aquí para que no llegue a lo que hay debajo.
    Box(Modifier.fillMaxSize().background(appColors.block).pointerInput(Unit) { detectTapGestures {} }) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.fillMaxWidth().pointerInput(animated) {
                    if (animated) detectTapGestures {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        water.change { splash(it.x / this@pointerInput.size.width) }
                    }
                },
            ) {
                BigAmount("$days", Modifier.fillMaxWidth(), Color.White.copy(alpha = 0.22f), style)
                BigAmount(
                    "$days",
                    Modifier.fillMaxWidth().clearAndSetSemantics {}.drawWithContent {
                        water.frame
                        clipPath(water.shape(path, this.size)) { this@drawWithContent.drawContent() }
                    },
                    Color.White, style,
                )
            }
            Text("días seguidos", style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
            Text(
                when (days) {
                    7 -> "Una semana completa anotando"
                    30 -> "Un mes entero sin fallar"
                    else -> "Cien días. Ya es costumbre"
                },
                Modifier.padding(top = 8.dp, bottom = 48.dp), style = MaterialTheme.typography.titleMedium, color = Color.White,
                textAlign = TextAlign.Center,
            )
            Button(
                onClose, Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            ) { Text("Seguir", style = MaterialTheme.typography.titleMedium) }
        }
    }
}
