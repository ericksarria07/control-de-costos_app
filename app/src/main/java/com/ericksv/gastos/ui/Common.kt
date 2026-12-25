package com.ericksv.gastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ericksv.gastos.domain.BudgetLevel
import com.ericksv.gastos.domain.Budgets
import com.ericksv.gastos.domain.Money
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish: Locale = Locale.forLanguageTag("es")
private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", spanish)
private val shortMonthFormat = DateTimeFormatter.ofPattern("LLL", spanish)
private val dayFormat = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", spanish)
private val fullFormat = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", spanish)

private fun String.capitalized() = replaceFirstChar { it.titlecase(spanish) }
fun YearMonth.label() = format(monthFormat).capitalized()

/** "1 movimiento" o "3 movimientos". */
fun count(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"

/** "noviembre", para usar dentro de una frase. */
fun YearMonth.monthName(): String = format(DateTimeFormatter.ofPattern("LLLL", spanish))
fun YearMonth.shortLabel(): String = format(shortMonthFormat).trimEnd('.')
/** "martes 15". */
fun LocalDate.weekLabel(): String = format(DateTimeFormatter.ofPattern("EEEE d", spanish))
/** "vie", para el margen de los días. */
fun LocalDate.shortWeekday(): String = format(DateTimeFormatter.ofPattern("EEE", spanish)).trimEnd('.')
/** Inicial del día de la semana, de lunes a domingo. */
fun LocalDate.initial() = "LMMJVSD"[dayOfWeek.value - 1].toString()
fun LocalDate.fullLabel(): String = format(fullFormat)
fun LocalDate.dayLabel() = when (this) {
    LocalDate.now() -> "Hoy"
    LocalDate.now().minusDays(1) -> "Ayer"
    else -> format(dayFormat).capitalized()
}

/** Mes como título a la izquierda y flechas a la derecha. [actions] agrega botones después de las flechas. */
@Composable
fun MonthSwitcher(
    month: YearMonth, onMove: (Long) -> Unit, modifier: Modifier = Modifier, actions: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        // Se reduce si no cabe junto a los botones, por ejemplo "Septiembre 2026" con letra grande.
        BigAmount(month.label(), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
        IconButton({ onMove(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior") }
        IconButton({ onMove(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente") }
        actions()
    }
}

/** Monto grande en una sola línea: se reduce si no cabe, nunca se corta. */
@Composable
fun BigAmount(
    text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface,
    style: TextStyle = MaterialTheme.typography.displaySmall,
) = BasicText(
    text, modifier, style = style.copy(color = color), maxLines = 1, softWrap = false,
    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
)

/** Barra gruesa: en negro lo que salió y el resto del color de [rest]. */
@Composable
fun SpentBar(fraction: Float, rest: Color, modifier: Modifier = Modifier, spent: Color = appColors.spent, height: Dp = 10.dp) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val gap = 3.dp.toPx()
        val radius = CornerRadius(minOf(size.height / 2, 6.dp.toPx()))
        val cut = size.width * fraction.coerceIn(0f, 1f)
        if (cut > 0f) drawRoundRect(spent, size = Size(cut, size.height), cornerRadius = radius)
        val start = if (cut > 0f) cut + gap else 0f
        if (start < size.width) drawRoundRect(rest, Offset(start, 0f), Size(size.width - start, size.height), radius)
    }
}

@Composable
fun BudgetBar(name: String, spent: Long, limit: Long, money: (Long) -> String, modifier: Modifier = Modifier) {
    val level = Budgets.level(spent, limit)
    val over = level == BudgetLevel.OVER
    val alert = MaterialTheme.colorScheme.error
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                "${money(spent)} de ${money(limit)}", style = MaterialTheme.typography.bodyLarge,
                color = if (over) alert else MaterialTheme.colorScheme.onSurface,
            )
        }
        SpentBar(
            spent.toFloat() / limit, rest = appColors.soft, spent = if (over) alert else appColors.spent,
            modifier = Modifier.clearAndSetSemantics {},
        )
        val left = when {
            spent > limit -> "Te pasaste por ${money(spent - limit)}"
            spent == limit -> "Llegaste al límite"
            level == BudgetLevel.NEAR -> "Ya usaste el ${Budgets.percent(spent, limit)} %. Te quedan ${money(limit - spent)}"
            else -> "Te quedan ${money(limit - spent)}"
        }
        Text(
            left, style = MaterialTheme.typography.bodySmall,
            color = if (over) alert else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AmountField(
    text: String, onChange: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, usd: Boolean = false, showError: Boolean = false,
) {
    val cents = Money.parse(text)
    val invalid = text.isNotBlank() && (cents == null || cents == 0L)
    AppField(
        text, onChange, modifier, label = label,
        isError = invalid && text != "0" || showError && (cents ?: 0) <= 0,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        supportingText = if (cents != null && cents > 0) Money.format(cents, usd) else "Escribe un monto mayor que cero",
        textStyle = MaterialTheme.typography.headlineSmall,
    )
}

/**
 * Agrega el símbolo, y un 0 de muestra si está vacío, al mismo texto que se escribe.
 * Al ser un solo texto, comparten línea y no pueden desalinearse.
 */
private class AmountTransformation(private val symbol: String, private val hint: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val shown = if (text.isEmpty()) AnnotatedString(symbol + "0", SpanStyle(hint)) else AnnotatedString(symbol) + text
        return TransformedText(shown, object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset + symbol.length
            override fun transformedToOriginal(offset: Int) = (offset - symbol.length).coerceIn(0, text.length)
        })
    }
}

/** Monto protagonista, sin caja. La letra se reduce según el ancho real para que siempre quepa. */
@Composable
fun HeroAmountField(
    text: String, onChange: (String) -> Unit, usd: Boolean, modifier: Modifier = Modifier, showError: Boolean = false,
    label: String = "Monto",
) {
    val cents = Money.parse(text)
    val error = (cents == null || cents == 0L) && (showError || text.isNotBlank() && text != "0")
    val symbol = if (usd) "US$" else "C$"
    val full = MaterialTheme.typography.displaySmall.copy(
        fontSize = 56.sp, lineHeight = 60.sp, color = MaterialTheme.colorScheme.onSurface,
    )
    val measurer = rememberTextMeasurer()
    val wanted = remember(text, symbol, full, measurer) { measurer.measure(symbol + text.ifEmpty { "0" }, full, maxLines = 1).size.width }
    val hint = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints {
            // Se deja un pequeño margen para el cursor.
            val scale = (constraints.maxWidth * 0.97f / wanted).coerceAtMost(1f)
            val style = full.copy(fontSize = full.fontSize * scale)
            BasicTextField(
                text, { onChange(it.take(16)) }, Modifier.fillMaxWidth().semantics { contentDescription = label },
                singleLine = true, textStyle = style, cursorBrush = SolidColor(appColors.yours),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = remember(symbol, hint) { AmountTransformation(symbol, hint) },
            )
        }
        val preview = cents?.takeIf { it > 0 }?.let { Money.format(it, usd) }
        val message = when {
            error -> "Escribe un monto mayor que cero"
            // Solo se muestra si aporta algo, como los separadores de miles.
            preview != null && preview != symbol + text -> preview
            else -> label
        }
        Text(
            message, style = MaterialTheme.typography.bodySmall,
            color = if (error) MaterialTheme.colorScheme.error else hint,
        )
    }
}

@Composable
fun SecondaryButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit,
) = OutlinedButton(
    onClick, modifier, enabled,
    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    content = content,
)

private val views = listOf(Option("C$", spoken = "Ver en córdobas"), Option("US$", spoken = "Ver en dólares"))

/** Cambia la moneda en que se ven los totales. El fondo sólido lo mantiene legible sobre el agua y sobre el azul. */
@Composable
fun CurrencyView(inDollars: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) =
    Choice(views, if (inDollars) 1 else 0, modifier.width(124.dp).background(MaterialTheme.colorScheme.surface, CircleShape)) { onChange(it == 1) }

private val currencies = listOf(Option("Córdobas", symbol = "C$"), Option("Dólares", symbol = "US$"))

@Composable
fun CurrencyToggle(usd: Boolean, onChange: (Boolean) -> Unit) = Choice(currencies, if (usd) 1 else 0) { onChange(it == 1) }

@Composable
fun Detail(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun ConfirmDialog(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) }, text = { Text(text) },
        confirmButton = { DialogButton(action, { onDismiss(); onConfirm() }, danger = true) },
        dismissButton = { DialogTextButton("Cancelar", onDismiss) },
    )
}

@Composable
fun EmptyNote(title: String, text: String, @DrawableRes illustration: Int? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (illustration != null) Image(painterResource(illustration), null, Modifier.padding(bottom = 12.dp).size(96.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Campo de texto con el estilo de la app: relleno suave, esquinas redondeadas, el nombre arriba y la ayuda o
 * el error debajo. [modifier] va a todo el bloque; [fieldModifier], solo a la caja (por ejemplo, para el foco).
 */
@Composable
fun AppField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier,
    singleLine: Boolean = true, label: String? = null, placeholder: String? = null, supportingText: String? = null,
    isError: Boolean = false, keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: (@Composable () -> Unit)? = null, textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    fieldModifier: Modifier = Modifier,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val error = MaterialTheme.colorScheme.error
    val focus = remember { FocusRequester() }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Tocar el nombre también activa el campo, como pasaba cuando iba dentro de la caja.
        if (label != null) {
            Text(
                label, Modifier.clickable(remember { MutableInteractionSource() }, indication = null) { focus.requestFocus() }
                    .clearAndSetSemantics {},
                style = MaterialTheme.typography.labelLarge, color = if (isError) error else muted,
            )
        }
        OutlinedTextField(
            value, onValueChange,
            fieldModifier.fillMaxWidth().focusRequester(focus).semantics { if (label != null) contentDescription = label },
            singleLine = singleLine, isError = isError, keyboardOptions = keyboardOptions, trailingIcon = trailingIcon,
            textStyle = textStyle, shape = RoundedCornerShape(16.dp),
            placeholder = placeholder?.let { { Text(it, style = textStyle) } },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = appColors.panel, unfocusedContainerColor = appColors.panel,
                errorContainerColor = appColors.panel, disabledContainerColor = appColors.panel,
                focusedBorderColor = appColors.yours, unfocusedBorderColor = Color.Transparent, errorBorderColor = error,
                cursorColor = appColors.yours, focusedPlaceholderColor = muted, unfocusedPlaceholderColor = muted,
            ),
        )
        if (supportingText != null) {
            Text(supportingText, style = MaterialTheme.typography.bodySmall, color = if (isError) error else muted)
        }
    }
}

/** Ventana con el estilo de la app: fondo de la pantalla, esquinas amplias y un borde fino en modo oscuro. */
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null, title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null, properties: DialogProperties = DialogProperties(),
) {
    val shape = RoundedCornerShape(28.dp)
    val edge = if (isSystemInDarkTheme()) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else Modifier
    AlertDialog(
        onDismissRequest, confirmButton, modifier.then(edge), dismissButton, icon = null, title = title, text = text,
        shape = shape, containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface, textContentColor = MaterialTheme.colorScheme.onSurface,
        properties = properties,
    )
}

/** Acción principal de una ventana: píldora negra (blanca en oscuro), o roja si borra algo. */
@Composable
fun DialogButton(text: String, onClick: () -> Unit, enabled: Boolean = true, danger: Boolean = false) = Button(
    onClick, enabled = enabled,
    colors = if (danger) {
        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
    } else {
        ButtonDefaults.buttonColors()
    },
) { Text(text) }

/** Acción secundaria de una ventana, como Cancelar. */
@Composable
fun DialogTextButton(text: String, onClick: () -> Unit, danger: Boolean = false) = TextButton(onClick) {
    Text(text, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
}
