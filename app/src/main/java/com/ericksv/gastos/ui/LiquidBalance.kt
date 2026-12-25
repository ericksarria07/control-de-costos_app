package com.ericksv.gastos.ui

import android.animation.ValueAnimator
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ericksv.gastos.domain.Liquid
import kotlin.math.abs

/** Une la simulación con la pantalla: [frame] cambia en cada cuadro y solo lo leen los dibujos. */
@Stable
internal class Water(level: Float) {
    val liquid = Liquid(level)
    var frame by mutableIntStateOf(0)
        private set
    var moving by mutableStateOf(false)
        private set
    private var lastLean = 0f

    fun change(action: Liquid.() -> Unit) {
        liquid.action()
        frame++
        moving = !liquid.calm
    }

    /** El pulso de la mano no cuenta como inclinar: si contara, el agua no descansaría nunca. */
    fun lean(value: Float) {
        if (abs(value - lastLean) < 0.05f) return
        lastLean = value
        change { lean(value) }
    }

    suspend fun run() {
        var last = withFrameNanos { it }
        while (!liquid.calm) {
            withFrameNanos { now ->
                liquid.step((now - last) / 1e9f)
                last = now
                frame++
            }
        }
        moving = false
    }

    /** Todo lo que está bajo la superficie. [mirrored] y [lift] dan la segunda ola, la del fondo. */
    fun shape(path: Path, size: Size, mirrored: Boolean = false, lift: Float = 0f): Path {
        val last = Liquid.COLUMNS - 1
        path.rewind()
        path.moveTo(0f, size.height)
        for (i in 0..last) {
            val surface = liquid.surface(if (mirrored) last - i else i)
            path.lineTo(size.width * i / last, size.height * (1f - surface) - if (surface > 0f) lift else 0f)
        }
        path.lineTo(size.width, size.height)
        path.close()
        return path
    }
}

/**
 * "Te quedan" dentro de un recipiente: el agua es la parte de los ingresos que queda. El texto se dibuja dos veces,
 * oscuro fuera del agua y blanco dentro, y la ola decide cuál se ve en cada punto.
 */
@Composable
fun LiquidBalance(label: String, amount: String, short: Boolean, income: Long, spent: Long, modifier: Modifier = Modifier) {
    val animated = remember { ValueAnimator.areAnimatorsEnabled() }
    val target = Liquid.levelFor(income, spent)
    // Se llena una vez al abrir la app; al volver a Inicio sigue donde estaba.
    var shown by rememberSaveable { mutableFloatStateOf(0f) }
    val water = remember { Water(shown) }
    LaunchedEffect(target) {
        shown = target
        water.change { fillTo(target); if (!animated) settle() }
    }
    if (animated) {
        LaunchedEffect(water.moving) { if (water.moving) water.run() }
        LeanEffect(water::lean)
    }

    val haptics = LocalHapticFeedback.current
    val panel = appColors.panel
    val liquid = appColors.block
    val behind = appColors.soft.copy(alpha = 0.55f)
    val ink = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(28.dp)
    val front = remember { Path() }
    val back = remember { Path() }

    Box(
        modifier.fillMaxWidth().clip(shape).background(panel)
            .drawBehind { water.frame; drawPath(water.shape(back, size, mirrored = true, lift = 7.dp.toPx()), behind) }
            .pointerInput(animated) {
                if (animated) detectTapGestures {
                    if (target > 0f) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    water.change { splash(it.x / size.width) }
                }
            },
        propagateMinConstraints = true,
    ) {
        Words(label, amount, ink, if (short) MaterialTheme.colorScheme.error else ink)
        Words(
            label, amount, Color.White, Color.White,
            Modifier.matchParentSize().clearAndSetSemantics {}.drawWithContent {
                water.frame
                clipPath(water.shape(front, size)) {
                    drawRect(liquid)
                    this@drawWithContent.drawContent()
                }
            },
        )
    }
}

@Composable
private fun Words(label: String, amount: String, labelColor: Color, amountColor: Color, modifier: Modifier = Modifier) =
    Column(
        modifier.fillMaxWidth().heightIn(min = 172.dp).padding(horizontal = 22.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = labelColor)
        BigAmount(amount, Modifier.fillMaxWidth(), color = amountColor)
    }

/** Inclinación del teléfono, solo mientras Inicio está a la vista. No necesita permiso y no se guarda. */
@Composable
internal fun LeanEffect(onLean: (Float) -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    LifecycleResumeEffect(Unit) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // El sensor no gira con la pantalla.
                val side = when (view.display?.rotation) {
                    Surface.ROTATION_90 -> -event.values[1]
                    Surface.ROTATION_180 -> -event.values[0]
                    Surface.ROTATION_270 -> event.values[1]
                    else -> event.values[0]
                }
                onLean((side / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose { manager.unregisterListener(listener) }
    }
}
