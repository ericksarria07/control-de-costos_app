package com.ericksv.gastos.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.sqrt

object DayHeat {
    /** Suma de cada día del mes, empezando por el 1. [items] son pares de fecha AAAA-MM-DD y monto. */
    fun byDay(month: YearMonth, items: List<Pair<String, Long>>): List<Long> {
        val days = LongArray(month.lengthOfMonth())
        items.forEach { (date, cents) -> LocalDate.parse(date).let { if (YearMonth.from(it) == month) days[it.dayOfMonth - 1] += cents } }
        return days.toList()
    }

    /** De 0 a 1. Con raíz cuadrada, para que un pago grande no apague a los demás días. */
    fun intensity(cents: Long, top: Long): Float = if (cents <= 0 || top <= 0) 0f else sqrt(cents.toDouble() / top).toFloat().coerceAtMost(1f)
}
