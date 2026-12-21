package com.ericksv.gastos.domain

import java.time.YearMonth

/** Gasto de una categoría en un mes ([month] en formato AAAA-MM). */
data class CategoryMonth(val month: String, val categoryId: Long, val cents: Long)

data class MonthValue(val month: YearMonth, val cents: Long)

object Spending {
    /** Total gastado en cada uno de los [count] meses que terminan en [last], con los meses sin gastos en cero. */
    fun months(rows: List<CategoryMonth>, last: YearMonth, count: Int): List<MonthValue> {
        val totals = rows.groupBy { it.month }.mapValues { (_, items) -> items.sumOf { it.cents } }
        return (count - 1 downTo 0).map { last.minusMonths(it.toLong()) }.map { MonthValue(it, totals[it.toString()] ?: 0) }
    }

    fun byCategory(rows: List<CategoryMonth>): Map<Long, Long> =
        rows.groupBy { it.categoryId }.mapValues { (_, items) -> items.sumOf { it.cents } }

    /** Hasta qué día del mes anterior se compara: el mismo día si [month] es el actual, o el mes completo si ya pasó. */
    fun comparedUntil(month: YearMonth, today: java.time.LocalDate): Int {
        val previous = month.minusMonths(1).lengthOfMonth()
        return if (YearMonth.from(today) == month) minOf(today.dayOfMonth, previous) else previous
    }
}
