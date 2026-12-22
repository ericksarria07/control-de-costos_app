package com.ericksv.gastos.domain

import java.time.LocalDate

/** Días seguidos en los que se anotó algo ese mismo día. */
data class Streak(
    val days: Int = 0,
    /** Hoy ya cuenta. Si no, la racha de ayer sigue viva hasta medianoche. */
    val today: Boolean = false,
    /** Los últimos siete días, terminando hoy. */
    val week: List<Boolean> = List(WEEK) { false },
) {
    /** Meta que se alcanza justo hoy, o null. */
    val goal: Int? = days.takeIf { today && it in GOALS }

    companion object {
        const val WEEK = 7
        val GOALS = listOf(7, 30, 100)

        /** [noted] son fechas AAAA-MM-DD. */
        fun of(noted: Collection<String>, today: LocalDate): Streak {
            val set = noted.toHashSet()
            fun counts(date: LocalDate) = date.toString() in set
            val start = if (counts(today)) today else today.minusDays(1)
            return Streak(
                days = generateSequence(start) { it.minusDays(1) }.takeWhile(::counts).count(),
                today = counts(today), week = (WEEK - 1 downTo 0).map { counts(today.minusDays(it.toLong())) },
            )
        }
    }
}
