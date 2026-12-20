package com.ericksv.gastos.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/** Todo el dinero se guarda en centavos (Long) para no perder precisión. */
object Money {
    /** Tope de un movimiento: 999 999 999,99. Evita desbordamientos al sumar. */
    const val MAX_CENTS = 99_999_999_999L

    /**
     * Convierte lo que escribe la persona en centavos, o null si no es un monto válido.
     * Acepta punto o coma decimal, y separadores de miles bien colocados.
     */
    fun parse(text: String): Long? {
        val clean = text.trim().replace(" ", "").replace("\u00A0", "")
        if (clean.isEmpty() || clean.any { it !in '0'..'9' && it != '.' && it != ',' }) return null

        val lastSep = clean.indexOfLast { it == '.' || it == ',' }
        val decimals = if (lastSep < 0) 0 else clean.length - lastSep - 1
        val isDecimal = lastSep >= 0 && decimals <= 2
        val whole = if (isDecimal) clean.substring(0, lastSep) else clean
        val fraction = if (isDecimal) clean.substring(lastSep + 1) else ""

        val separators = whole.filter { it == '.' || it == ',' }.toSet()
        if (separators.size > 1) return null
        if (separators.isNotEmpty()) {
            val sep = separators.first()
            if (isDecimal && clean[lastSep] == sep) return null
            val groups = whole.split(sep)
            if (groups.first().length !in 1..3 || groups.drop(1).any { it.length != 3 }) return null
        }
        val digits = whole.filter(Char::isDigit)
        if (digits.isEmpty() && fraction.isEmpty()) return null
        val cents = BigDecimal("${digits.ifEmpty { "0" }}.${fraction.ifEmpty { "0" }}")
            .setScale(2, RoundingMode.UNNECESSARY).movePointRight(2)
        return if (cents > BigDecimal(MAX_CENTS)) null else cents.toLong()
    }

    /** Texto para volver a editar un monto: sin símbolo ni miles. */
    fun toInput(cents: Long): String =
        if (cents % 100 == 0L) "${cents / 100}" else "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"

    /** Monto corto para las barras: 950, 12.5k, 1.2M. */
    fun compact(cents: Long): String {
        val units = abs(cents) / 100.0
        val (value, suffix) = when {
            units >= 999_950 -> units / 1_000_000 to "M"
            units >= 999.5 -> units / 1000 to "k"
            else -> units to ""
        }
        val number = DecimalFormat(if (suffix.isEmpty()) "0" else "0.#", DecimalFormatSymbols(Locale.US)).format(value)
        return (if (cents < 0 && number != "0") "−" else "") + number + suffix
    }

    /** C$1,234.50 o US$20. El formato es el de Nicaragua, sin depender del idioma del teléfono. */
    fun format(cents: Long, usd: Boolean = false): String {
        val pattern = if (cents % 100 == 0L) "#,##0" else "#,##0.00"
        val number = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US)).format(BigDecimal.valueOf(abs(cents), 2))
        return (if (cents < 0) "−" else "") + (if (usd) "US$" else "C$") + number
    }
}
