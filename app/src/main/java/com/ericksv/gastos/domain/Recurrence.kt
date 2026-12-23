package com.ericksv.gastos.domain

import java.time.LocalDate
import java.time.YearMonth

object Recurrence {
    /** El día 31 cae en el último día de los meses cortos. */
    fun dateIn(month: YearMonth, day: Int): LocalDate = month.atDay(day.coerceIn(1, month.lengthOfMonth()))

    /** Si ese día toca un pago que todavía no se ha anotado. */
    fun isDue(day: Int, firstMonth: YearMonth, lastMonth: YearMonth?, date: LocalDate): Boolean {
        val month = YearMonth.from(date)
        return dateIn(month, day) == date && month >= firstMonth && (lastMonth == null || month > lastMonth)
    }

    /**
     * Fechas que toca anotar hasta hoy. [firstMonth] es el primer mes en que aplica el pago
     * y [lastMonth] el último mes ya anotado (null si ninguno).
     */
    fun pending(day: Int, firstMonth: YearMonth, lastMonth: YearMonth?, today: LocalDate): List<LocalDate> {
        val start = lastMonth?.plusMonths(1)?.let { maxOf(it, firstMonth) } ?: firstMonth
        return generateSequence(start) { it.plusMonths(1) }
            .takeWhile { it <= YearMonth.from(today) }
            .map { dateIn(it, day) }
            .filter { it <= today }
            .toList()
    }
}
