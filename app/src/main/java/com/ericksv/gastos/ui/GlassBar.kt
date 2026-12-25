package com.ericksv.gastos.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlin.math.roundToInt

data class Tab(val route: String, val label: String, val icon: ImageVector)

val BarHeight = 64.dp
val BarMargin = 12.dp

/** Espacio que las listas dejan abajo para que la barra nunca tape su última fila. */
val LocalBarSpace = compositionLocalOf { 0.dp }

private val IconSize = 24.dp
private val LabelGap = 8.dp
private val CapsulePadding = 16.dp
private val MinTouch = 48.dp
private const val MAX_LABEL_SCALE = 1.2f

internal val CapsuleSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 380f)

internal class Span(val start: Float, val width: Float)

/** La cápsula es el promedio de las opciones según su avance: así se desliza de una a otra. */
internal fun capsuleSpan(values: List<Float>, starts: List<Float>, widths: List<Float>): Span {
    val total = values.sum().coerceAtLeast(0.001f)
    fun average(of: List<Float>) = values.indices.sumOf { (values[it] * of[it]).toDouble() }.toFloat() / total
    return Span(average(starts), average(widths))
}

/**
 * Barra flotante de vidrio con el botón Anotar al lado. [backdrop] es el contenido que pasa por detrás;
 * esta barra debe quedar fuera de él, porque leerse a sí misma cierra la app.
 */
@Composable
fun GlassBar(
    tabs: List<Tab>, selected: Int, backdrop: Backdrop, onSelect: (Tab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier,
) {
    Row(
        modifier.padding(horizontal = BarMargin).widthIn(max = 480.dp).fillMaxWidth().height(BarHeight),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val density = LocalDensity.current
        // Los nombres crecen con la letra del teléfono, pero con un tope para que quepan.
        val barDensity = remember(density) { Density(density.density, density.fontScale.coerceAtMost(MAX_LABEL_SCALE)) }
        CompositionLocalProvider(LocalDensity provides barDensity) {
            Tabs(tabs, selected, onSelect, Modifier.weight(1f).fillMaxHeight().glass(backdrop).padding(6.dp))
        }
        AddButton(onAdd)
    }
}

@Composable
private fun Modifier.glass(backdrop: Backdrop): Modifier {
    val tint = appColors.glass
    // Sin desenfoque (Android 11 o anterior) la barra debe ser casi opaca para poder leerse.
    val surface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) tint else tint.copy(alpha = 0.95f)
    return drawBackdrop(
        backdrop = backdrop,
        shape = { CircleShape },
        effects = {
            vibrancy()
            blur(4.dp.toPx())
            lens(16.dp.toPx(), 32.dp.toPx())
        },
        onDrawSurface = { drawRect(surface) },
    ).border(1.dp, appColors.glassEdge, CircleShape)
}

@Composable
private fun Tabs(tabs: List<Tab>, selected: Int, onSelect: (Tab) -> Unit, modifier: Modifier) {
    // Cada pestaña tiene su propio avance de 0 a 1; si se toca otra a mitad de camino, todas siguen desde donde iban.
    val progress = tabs.mapIndexed { index, tab ->
        animateFloatAsState(if (index == selected) 1f else 0f, CapsuleSpring, label = tab.route)
    }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val labels = remember(tabs, style, measurer) { tabs.map { measurer.measure(it.label, style, maxLines = 1).size.width } }
    val capsule = appColors.capsule

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val others = with(density) { MinTouch.roundToPx() } * (tabs.size - 1)
        val around = with(density) { (CapsulePadding * 2).roundToPx() }
        val withIcon = around + with(density) { (IconSize + LabelGap).roundToPx() }
        // En pantallas muy estrechas la pestaña activa muestra solo el nombre.
        val compact = labels.max() + withIcon + others > constraints.maxWidth
        val expanded = labels.map { it + if (compact) around else withIcon }

        Layout(
            content = {
                Box(Modifier.background(capsule, CircleShape))
                tabs.forEachIndexed { index, tab -> TabItem(tab, index == selected, progress[index], compact) { onSelect(tab) } }
            },
            modifier = Modifier.selectableGroup(),
        ) { measurables, limits ->
            val values = progress.map { it.value.coerceAtLeast(0f) }
            val used = values.indices.sumOf { (values[it] * expanded[it]).toDouble() }.toFloat()
            val rest = values.sumOf { (1f - it).toDouble() }.toFloat().coerceAtLeast(0.001f)
            val slot = ((limits.maxWidth - used) / rest).coerceAtLeast(0f)
            val widths = values.indices.map { (values[it] * expanded[it] + (1f - values[it]) * slot).coerceAtLeast(0f) }
            val starts = widths.runningFold(0f) { sum, width -> sum + width }
            val span = capsuleSpan(values, starts, widths)

            val height = limits.maxHeight
            val background = measurables[0].measure(Constraints.fixed(span.width.roundToInt(), height))
            val items = measurables.drop(1).mapIndexed { i, item -> item.measure(Constraints.fixed(widths[i].roundToInt(), height)) }
            layout(limits.maxWidth, height) {
                background.placeRelative(span.start.roundToInt(), 0)
                items.forEachIndexed { i, item -> item.placeRelative(starts[i].roundToInt(), 0) }
            }
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, progress: State<Float>, compact: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val scale by pressScale(interaction)
    val color by animateColorAsState(
        if (selected) appColors.onCapsule else MaterialTheme.colorScheme.onSurface, label = "color de ${tab.route}",
    )
    Box(
        Modifier
            .selectable(selected, interaction, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = tab.label },
        Alignment.Center,
    ) {
        Row(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }, verticalAlignment = Alignment.CenterVertically) {
            Icon(tab.icon, null, if (compact) Modifier.reveal { 1f - progress.value } else Modifier, tint = color)
            Text(
                tab.label, color = color, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
                modifier = Modifier.clearAndSetSemantics {}.reveal { progress.value }
                    .padding(start = if (compact) 0.dp else LabelGap),
            )
        }
    }
}

/** Abre o cierra el elemento a lo ancho según [fraction], sin recomponer en cada cuadro. */
internal fun Modifier.reveal(fraction: () -> Float) = this
    .graphicsLayer { alpha = fraction().coerceIn(0f, 1f) }
    .clipToBounds()
    .layout { measurable, constraints ->
        val item = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
        layout((item.width * fraction().coerceIn(0f, 1f)).roundToInt(), item.height) { item.placeRelative(0, 0) }
    }

@Composable
internal fun pressScale(interaction: MutableInteractionSource, pressed: Float = 0.88f): State<Float> {
    val isPressed by interaction.collectIsPressedAsState()
    return animateFloatAsState(if (isPressed) pressed else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "presión")
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val scale by pressScale(interaction)
    Box(
        Modifier.size(BarHeight).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape).background(appColors.block)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) { Icon(Icons.Default.Add, "Anotar", Modifier.size(28.dp), tint = Color.White) }
}
