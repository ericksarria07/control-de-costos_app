package com.ericksv.gastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/** Renglón de una cuenta: el nombre a la izquierda y el monto a la derecha. [mark] es su color en el anillo. */
@Composable
fun SumRow(
    label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface, mark: Color? = null,
    labelStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        if (mark != null) Box(Modifier.size(12.dp).background(mark, CircleShape))
        Text(label, style = labelStyle)
        BigAmount(value, Modifier.weight(1f), color, MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.End))
    }
}

/** Raya y resultado de la cuenta. */
@Composable
fun SumTotal(label: String, value: String, color: Color, mark: Color? = null) {
    HorizontalDivider(Modifier.padding(vertical = 4.dp), 2.dp, MaterialTheme.colorScheme.onSurface)
    SumRow(label, value, color, mark, MaterialTheme.typography.titleMedium)
}

private val MarginWidth = 40.dp

/** Margen izquierdo de la lista. Con [date] null queda en blanco, para los demás renglones de ese día. */
@Composable
fun DayMargin(date: LocalDate?) {
    if (date == null) return Box(Modifier.width(MarginWidth))
    Column(Modifier.width(MarginWidth).clearAndSetSemantics { contentDescription = date.dayLabel() }) {
        MarginNumber(date.dayOfMonth)
        BigAmount(
            if (date == LocalDate.now()) "hoy" else date.shortWeekday(), color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Día en el margen. Se reduce si no cabe con la letra grande. */
@Composable
fun MarginNumber(day: Int, modifier: Modifier = Modifier) =
    BigAmount("$day", modifier.width(MarginWidth), style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 26.sp))
