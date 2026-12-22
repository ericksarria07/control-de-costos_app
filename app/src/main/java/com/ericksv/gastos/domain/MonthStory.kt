package com.ericksv.gastos.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/** Lo que las historias necesitan de un movimiento. [date] en formato AAAA-MM-DD. */
data class StoryEntry(val date: String, val cents: Long, val categoryId: Long, val isIncome: Boolean)

/** Resumen de un mes terminado, listo para contarlo. Los porcentajes van de 0 a 100. */
data class MonthStory(
    val month: YearMonth,
    val entries: Int,
    /** Días del mes en los que se anotó algo. */
    val daysNoted: Int,
    val income: Long,
    val spent: Long,
    /** Gastado el mes anterior; cero si no hubo gastos. */
    val before: Long,
    val starCategory: Long,
    val starCents: Long,
    val dearestDay: LocalDate,
    val dearestCents: Long,
    /** Gasto de cada día del mes, empezando por el 1. */
    val byDay: List<Long>,
    /** Guardado menos retirado. */
    val saved: Long,
) {
    val left = income - spent
    val starPercent = percent(starCents, spent)
    /** Parte de los ingresos que quedó; null sin ingresos o si se gastó de más. */
    val leftPercent: Int? = if (income > 0 && left >= 0) percent(left, income) else null
    /** Cuánto cambió el gasto frente al mes anterior: negativo si fue menos. Null si no hay con qué comparar. */
    val changePercent: Int? = if (before > 0) ((spent - before) * 100.0 / before).roundToInt() else null

    companion object {
        /** La tarjeta de Inicio se ofrece los primeros días del mes siguiente. */
        const val DAYS = 7

        /** Mes que toca contar hoy, o null si ya pasó el plazo o ya se vio ([seen] en formato AAAA-MM). */
        fun due(today: LocalDate, seen: String): YearMonth? =
            YearMonth.from(today).minusMonths(1).takeIf { today.dayOfMonth <= DAYS && it.toString() != seen }

        /** Null si en el mes no hubo ningún gasto: no hay historia que contar. */
        fun of(month: YearMonth, entries: List<StoryEntry>, before: Long, saved: Long): MonthStory? {
            val expenses = entries.filter { !it.isIncome && it.cents > 0 }
            if (expenses.isEmpty()) return null
            // Si hay empate gana la primera en orden, para que siempre salga la misma.
            val star = expenses.groupBy { it.categoryId }.mapValues { (_, items) -> items.sumOf { it.cents } }
                .entries.sortedBy { it.key }.maxBy { it.value }
            val days = expenses.groupBy { LocalDate.parse(it.date).dayOfMonth }.mapValues { (_, items) -> items.sumOf { it.cents } }
            val dearest = days.entries.sortedBy { it.key }.maxBy { it.value }
            return MonthStory(
                month, entries.size, entries.map { it.date }.distinct().size,
                income = entries.filter { it.isIncome }.sumOf { it.cents }, spent = expenses.sumOf { it.cents }, before = before,
                starCategory = star.key, starCents = star.value,
                dearestDay = month.atDay(dearest.key), dearestCents = dearest.value,
                byDay = (1..month.lengthOfMonth()).map { days[it] ?: 0 }, saved = saved,
            )
        }

        private fun percent(part: Long, total: Long) = if (total <= 0) 0 else (part * 100.0 / total).roundToInt()
    }
}
