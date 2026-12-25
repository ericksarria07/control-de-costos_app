package com.ericksv.gastos.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import kotlin.math.roundToInt

/**
 * Opción de un selector. El icono, o el símbolo de la moneda, solo se ve mientras está elegida.
 * [spoken] es lo que leen los lectores de pantalla cuando el nombre es una abreviatura.
 */
data class Option(val label: String, val icon: ImageVector? = null, val symbol: String? = null, val spoken: String? = null)

private val ChoiceHeight = 48.dp
private val CapsuleMargin = 4.dp
private val SidePadding = 8.dp
private val MarkSize = 18.dp
private val MarkGap = 6.dp

/**
 * Avance de 0 a 1 de cada opción. Se puede guardar fuera del selector para que la cápsula siga deslizándose
 * aunque el formulario que lo contiene cambie por otro.
 */
@Composable
fun rememberChoiceMotion(count: Int, selected: Int): List<State<Float>> =
    List(count) { animateFloatAsState(if (it == selected) 1f else 0f, CapsuleSpring, label = "opción $it") }

/** Selector de una sola opción con el vidrio de la barra de navegación. Los nombres siempre quedan visibles. */
@Composable
fun Choice(
    options: List<Option>, selected: Int, modifier: Modifier = Modifier,
    motion: List<State<Float>> = rememberChoiceMotion(options.size, selected), onSelect: (Int) -> Unit,
) {
    val track = appColors.glass
    val haptics = LocalHapticFeedback.current
    val edge = appColors.choiceEdge
    BoxWithConstraints(
        modifier.fillMaxWidth().height(ChoiceHeight).background(track, CircleShape).border(1.dp, edge, CircleShape)
            .padding(horizontal = CapsuleMargin),
    ) {
        val full = MaterialTheme.typography.labelLarge
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val width = constraints.maxWidth
        val fit = remember(options, full, measurer, density, width) {
            fun measure(text: String, style: TextStyle) = measurer.measure(text, style, maxLines = 1).size.width
            with(density) {
                val padding = (SidePadding * 2).roundToPx()
                val names = options.map { measure(it.label, full) }
                val marks = options.map {
                    val mark = it.symbol?.let { text -> measure(text, full) } ?: if (it.icon != null) MarkSize.roundToPx() else 0
                    if (mark > 0) mark + MarkGap.roundToPx() else 0
                }
                val room = width - padding * options.size
                // Si falta espacio, primero se quita el icono y después se reduce la letra.
                val scale = (room * 0.98f / names.sum()).coerceAtMost(1f)
                val style = if (scale < 1f) full.copy(fontSize = full.fontSize * scale) else full
                val showMark = names.sum() + marks.max() <= room
                ChoiceFit(style, names.map { (it * scale).roundToInt() + padding }, if (showMark) marks else marks.map { 0 }, showMark)
            }
        }

        // Copia de los nombres en el color de la cápsula: es lo único que lee el vidrio, nunca la pantalla que lo contiene.
        val base = MaterialTheme.colorScheme.surface
        val capsule = appColors.capsule.compositeOver(track.compositeOver(base))
        val names = rememberLayerBackdrop {
            drawRect(capsule)
            drawContent()
        }
        ChoiceRow(fit, motion, Modifier.matchParentSize().selectableGroup()) {
            options.forEachIndexed { index, option ->
                val interaction = remember { MutableInteractionSource() }
                val scale by pressScale(interaction, pressed = 0.94f)
                Box(
                    Modifier.semantics { option.spoken?.let { contentDescription = it } }.selectable(index == selected, interaction, indication = null, role = Role.RadioButton) {
                        if (index != selected) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(index)
                        }
                    },
                    Alignment.Center,
                ) {
                    OptionContent(
                        option, fit, motion[index], MaterialTheme.colorScheme.onSurface,
                        Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
                    )
                }
            }
        }
        ChoiceRow(fit, motion, Modifier.matchParentSize().clearAndSetSemantics {}.alpha(0f).layerBackdrop(names)) {
            options.forEachIndexed { index, option ->
                Box(contentAlignment = Alignment.Center) { OptionContent(option, fit, motion[index], appColors.onCapsule) }
            }
        }
        Box(
            Modifier.fillMaxHeight().padding(vertical = CapsuleMargin)
                .layout { measurable, limits ->
                    val span = fit.slots(motion, width).capsule
                    val item = measurable.measure(Constraints.fixed(span.width.roundToInt(), limits.maxHeight))
                    layout(width, item.height) { item.placeRelative(span.start.roundToInt(), 0) }
                }
                .drawBackdrop(
                    backdrop = names,
                    shape = { CircleShape },
                    effects = {
                        // Quieta, dobla poco para no manchar el borde con restos de letras; al deslizarse, se nota más.
                        val moving = ((1f - motion.maxOf { it.value }) * 2f).coerceIn(0f, 1f)
                        lens(10.dp.toPx(), (7 + 15 * moving).dp.toPx())
                    },
                    shadow = null,
                ),
        )
    }
}

private class Slots(val starts: List<Float>, val widths: List<Float>, val capsule: Span)

private class ChoiceFit(val style: TextStyle, val names: List<Int>, val marks: List<Int>, val showMark: Boolean) {
    /** Reparte el ancho: cada opción ocupa su nombre, más su icono según su avance, y lo que sobra va por igual. */
    fun slots(motion: List<State<Float>>, total: Int): Slots {
        val values = motion.map { it.value.coerceAtLeast(0f) }
        val wanted = values.indices.map { names[it] + values[it] * marks[it] }
        val extra = (total - wanted.sum()) / values.size
        val widths = wanted.map { (it + extra).coerceAtLeast(0f) }
        val starts = widths.runningFold(0f) { sum, width -> sum + width }
        return Slots(starts, widths, capsuleSpan(values, starts, widths))
    }
}

@Composable
private fun ChoiceRow(fit: ChoiceFit, motion: List<State<Float>>, modifier: Modifier, content: @Composable () -> Unit) =
    Layout(content, modifier) { measurables, limits ->
        val slots = fit.slots(motion, limits.maxWidth)
        val items = measurables.mapIndexed { i, item ->
            item.measure(Constraints.fixed(slots.widths[i].roundToInt(), limits.maxHeight))
        }
        layout(limits.maxWidth, limits.maxHeight) {
            items.forEachIndexed { i, item -> item.placeRelative(slots.starts[i].roundToInt(), 0) }
        }
    }

@Composable
private fun OptionContent(option: Option, fit: ChoiceFit, progress: State<Float>, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (fit.showMark) {
            Box(Modifier.clearAndSetSemantics {}.reveal { progress.value }.padding(end = MarkGap)) {
                if (option.symbol != null) Text(option.symbol, color = color, style = fit.style, maxLines = 1, softWrap = false)
                else if (option.icon != null) Icon(option.icon, null, Modifier.size(MarkSize), tint = color)
            }
        }
        Text(option.label, color = color, style = fit.style, maxLines = 1, softWrap = false)
    }
}
