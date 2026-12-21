package com.ericksv.gastos.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.MonthValue
import java.time.YearMonth
import kotlin.math.abs

/**
 * Barras de varios meses en la misma escala: hacia arriba los positivos y hacia abajo, en rojo, los negativos.
 * El mes [selected] va en [current] y los demás en [other]. Al tocar un mes se pasa a él.
 */
@Composable
fun MonthBars(
    items: List<MonthValue>, selected: YearMonth, current: Color, other: Color, onPick: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    val up = items.maxOfOrNull { it.cents }?.coerceAtLeast(0) ?: 0
    val down = items.minOfOrNull { it.cents }?.coerceAtMost(0)?.let(::abs) ?: 0
    val range = (up + down).coerceAtLeast(1)
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val grow by animateFloatAsState(if (shown) 1f else 0f, tween(900, easing = FastOutSlowInEasing), label = "barras")
    val negative = MaterialTheme.colorScheme.error
    val axis = MaterialTheme.colorScheme.outlineVariant
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.clearAndSetSemantics {}) {
            Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(140.dp)) {
                val slot = size.width / items.size.coerceAtLeast(1)
                val width = slot * 0.56f
                val zero = size.height * up / range
                val radius = CornerRadius(6.dp.toPx())
                items.forEachIndexed { index, item ->
                    val height = size.height * abs(item.cents) / range * grow
                    val color = when {
                        item.cents < 0 -> negative
                        item.month == selected -> current
                        else -> other
                    }
                    drawRoundRect(
                        color, Offset(slot * index + (slot - width) / 2, if (item.cents < 0) zero else zero - height),
                        Size(width, height), radius,
                    )
                }
                drawLine(axis, Offset(0f, zero), Offset(size.width, zero), 1.dp.toPx())
            }
            Row(Modifier.padding(top = 6.dp)) {
                items.forEach { item ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            item.month.shortLabel(), maxLines = 1, style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (item.month == selected) FontWeight.Bold else FontWeight.Normal,
                        )
                        Text(
                            Money.compact(item.cents), maxLines = 1, style = MaterialTheme.typography.labelSmall,
                            color = if (item.cents < 0) negative else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        // Cada mes es un botón del alto de toda la gráfica, para que sea fácil de tocar.
        Row(Modifier.matchParentSize()) {
            items.forEach { item ->
                Box(
                    Modifier.weight(1f).fillMaxSize()
                        .clickable(role = Role.Button, onClickLabel = "Ver este mes") { if (item.month != selected) onPick(item.month) }
                        .semantics {
                            contentDescription = "${item.month.label()}: ${Money.format(item.cents)}"
                            this.selected = item.month == selected
                        },
                )
            }
        }
    }
}
