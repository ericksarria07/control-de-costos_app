package com.ericksv.gastos.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object CopyReminder {
    const val DAYS = 14

    /** Toca avisar si la última copia automática, o la espera de la primera desde [since], ya lleva demasiados días. */
    fun isDue(last: LocalDate?, since: LocalDate, today: LocalDate): Boolean =
        ChronoUnit.DAYS.between(listOfNotNull(last, since).max(), today) >= DAYS
}
