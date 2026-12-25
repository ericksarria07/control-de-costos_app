package com.ericksv.gastos.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth

/** La tasa son córdobas por dólar con cuatro decimales, como entero: 36.6243 se guarda como 366243. */
object Exchange {
    private const val DECIMALS = 4
    const val MAX_RATE = 10_000_000L
    private val format = Regex("[0-9]{1,4}([.,][0-9]{1,4})?")

    fun parse(text: String): Long? {
        val clean = text.trim()
        if (!format.matches(clean)) return null
        return BigDecimal(clean.replace(',', '.')).movePointRight(DECIMALS).toLong().takeIf(::isValid)
    }

    fun isValid(rate: Long) = rate in 1..MAX_RATE

    fun toInput(rate: Long): String =
        BigDecimal.valueOf(rate, DECIMALS).stripTrailingZeros().let { if (it.scale() < 2) it.setScale(2) else it }
            .toPlainString()

    fun format(rate: Long): String = "C$" + toInput(rate)

    /** Valor en centavos de córdoba, o null si queda fuera de lo que admite un movimiento. */
    fun toCordobas(usdCents: Long, rate: Long): Long? =
        BigDecimal.valueOf(usdCents).multiply(BigDecimal.valueOf(rate, DECIMALS))
            .setScale(0, RoundingMode.HALF_UP)
            .takeIf { it >= BigDecimal.ONE && it <= BigDecimal.valueOf(Money.MAX_CENTS) }?.toLong()

    /** Dólares que corresponden a [cordobaCents], con los mismos topes. */
    fun toDollars(cordobaCents: Long, rate: Long): Long? =
        BigDecimal.valueOf(cordobaCents).divide(BigDecimal.valueOf(rate, DECIMALS), 0, RoundingMode.HALF_UP)
            .takeIf { it >= BigDecimal.ONE && it <= BigDecimal.valueOf(Money.MAX_CENTS) }?.toLong()

    /** Cuánto es un total en dólares, solo para mostrarlo: admite cero, negativos y cualquier tamaño. */
    fun inDollars(cordobaCents: Long, rate: Long): Long =
        BigDecimal.valueOf(cordobaCents).divide(BigDecimal.valueOf(rate, DECIMALS), 0, RoundingMode.HALF_UP).toLong()

    /** Tasa a la que salió un cambio, o null si los montos no son válidos. */
    fun effectiveRate(usdCents: Long, cordobaCents: Long): Long? {
        if (usdCents !in 1..Money.MAX_CENTS || cordobaCents !in 1..Money.MAX_CENTS) return null
        return BigDecimal.valueOf(cordobaCents).movePointRight(DECIMALS)
            .divide(BigDecimal.valueOf(usdCents), 0, RoundingMode.HALF_UP)
            .takeIf { it <= BigDecimal.valueOf(MAX_RATE) }?.toLong()?.takeIf(::isValid)
    }

    private val day = Regex("<Fecha>([0-9]{4}-[0-9]{2}-[0-9]{2})</Fecha>\\s*<Valor>([0-9.]+)</Valor>")

    /** Lee la respuesta del Banco Central: fecha y tasa de cada día de [month]. Ignora lo que no sea válido. */
    fun parseMonth(xml: String, month: YearMonth): Map<String, Long> = day.findAll(xml).mapNotNull { match ->
        val (date, value) = match.destructured
        val rate = parse(value)
        if (rate != null && date.startsWith("$month-") && date.takeLast(2).toInt() in 1..month.lengthOfMonth()) {
            date to rate
        } else {
            null
        }
    }.toMap()
}
