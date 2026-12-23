package com.ericksv.gastos.domain

import java.time.LocalDate
import java.time.YearMonth

/** Lo que se anota ya pasó: la fecha es la de hoy o una anterior, nunca una futura. */
object EntryDate {
    fun isAllowed(date: LocalDate, today: LocalDate): Boolean = date <= today

    /** Fecha para algo que se anota mirando [month]: hoy si es el mes actual o uno futuro, y el último día si ya pasó. */
    fun inMonth(month: YearMonth, today: LocalDate): LocalDate = minOf(month.atEndOfMonth(), today)
}
