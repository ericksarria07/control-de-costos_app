package com.ericksv.gastos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.domain.BudgetLevel
import com.ericksv.gastos.domain.Budgets
import com.ericksv.gastos.domain.Money
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish: Locale = Locale.forLanguageTag("es")
private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", spanish)
private val dayFormat = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", spanish)
private val fullFormat = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", spanish)

private fun String.capitalized() = replaceFirstChar { it.titlecase(spanish) }
fun YearMonth.label() = format(monthFormat).capitalized()
fun LocalDate.fullLabel(): String = format(fullFormat)
fun LocalDate.dayLabel() = when (this) {
    LocalDate.now() -> "Hoy"
    LocalDate.now().minusDays(1) -> "Ayer"
    else -> format(dayFormat).capitalized()
}

@Composable
fun MonthSwitcher(month: YearMonth, onMove: (Long) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onMove(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior") }
        Text(
            month.label(), Modifier.weight(1f), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        IconButton({ onMove(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente") }
    }
}

@Composable
fun BudgetBar(name: String, spent: Long, limit: Long, money: (Long) -> String, modifier: Modifier = Modifier) {
    val level = Budgets.level(spent, limit)
    val color = when (level) {
        BudgetLevel.OK -> MaterialTheme.colorScheme.primary
        BudgetLevel.NEAR -> MaterialTheme.colorScheme.tertiary
        BudgetLevel.OVER -> MaterialTheme.colorScheme.error
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text("${Budgets.percent(spent, limit)} %", color = color, style = MaterialTheme.typography.titleSmall)
        }
        LinearProgressIndicator(
            progress = { (spent.toFloat() / limit).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(), color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {},
        )
        val left = when {
            spent > limit -> "Te pasaste por ${money(spent - limit)}"
            spent == limit -> "Llegaste al límite"
            else -> "Te quedan ${money(limit - spent)}"
        }
        Text(
            "${money(spent)} de ${money(limit)}. $left",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AmountField(
    text: String, onChange: (String) -> Unit, currency: String, label: String,
    modifier: Modifier = Modifier, showError: Boolean = false, emptyHint: String = "Escribe un monto mayor que cero",
) {
    val cents = Money.parse(text)
    val invalid = text.isNotBlank() && (cents == null || cents == 0L)
    OutlinedTextField(
        text, onChange, modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        isError = invalid && text != "0" || showError && (cents ?: 0) <= 0,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        supportingText = {
            Text(if (cents != null && cents > 0) Money.format(cents, currency) else emptyHint)
        },
        textStyle = MaterialTheme.typography.headlineSmall,
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) }, text = { Text(text) },
        confirmButton = {
            TextButton({ onDismiss(); onConfirm() }) { Text(action, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun EmptyNote(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
