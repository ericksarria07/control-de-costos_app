package com.ericksv.gastos.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Renglón de una cuenta: el nombre a la izquierda y el monto a la derecha. [mark] es su color en la barra. */
@Composable
fun SumRow(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface, mark: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        if (mark != null) Box(Modifier.size(12.dp).background(mark))
        Text(label, style = MaterialTheme.typography.bodyLarge)
        BigAmount(value, Modifier.weight(1f), color, MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.End))
    }
}

/** Raya y resultado de la cuenta. */
@Composable
fun SumTotal(label: String, value: String, color: Color, mark: Color? = null) {
    HorizontalDivider(Modifier.padding(top = 6.dp, bottom = 2.dp), 2.dp, MaterialTheme.colorScheme.onSurface)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        if (mark != null) Box(Modifier.size(12.dp).background(mark))
        Text(label, style = MaterialTheme.typography.titleMedium)
        BigAmount(value, Modifier.weight(1f), color, MaterialTheme.typography.displaySmall.copy(textAlign = TextAlign.End))
    }
}

/** Barra partida en tramos, cada uno con su fracción de 0 a 1 y su color. */
@Composable
fun PartsBar(parts: List<Pair<Float, Color>>, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        var start = 0f
        for ((fraction, color) in parts) {
            val width = size.width * fraction.coerceIn(0f, 1f)
            drawRect(color, Offset(start, 0f), Size(width.coerceAtMost(size.width - start), size.height))
            start += width
        }
    }
}

private val MarginWidth = 40.dp

/** Margen izquierdo de la libreta. Con [date] null queda en blanco, para los demás renglones de ese día. */
@Composable
fun DayMargin(date: LocalDate?) {
    if (date == null) return Box(Modifier.width(MarginWidth))
    Column(Modifier.width(MarginWidth).clearAndSetSemantics { contentDescription = date.dayLabel() }) {
        Text("${date.dayOfMonth}", style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false)
        Text(
            if (date == LocalDate.now()) "hoy" else date.shortWeekday(), maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
