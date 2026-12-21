package com.ericksv.gastos.domain

import java.time.LocalDateTime
import java.time.LocalTime

object Reminder {
    /** Próxima vez que toca el recordatorio: hoy si la hora aún no pasó, si no mañana. */
    fun nextRun(now: LocalDateTime, time: LocalTime): LocalDateTime {
        val today = now.toLocalDate().atTime(time)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /** "8:00 p. m.", como se dice en Nicaragua. */
    fun label(time: LocalTime): String =
        "${(time.hour + 11) % 12 + 1}:${"%02d".format(time.minute)} ${if (time.hour < 12) "a. m." else "p. m."}"
}

object Welcome {
    /** La bienvenida sale sin sesión, hasta que se elija usar la app sin cuenta, y tras iniciar sesión si falta decidir qué hacer con las copias. */
    fun shouldShow(signedIn: Boolean, mustChoose: Boolean, skipped: Boolean): Boolean = !skipped && (!signedIn || mustChoose)
}

object AppLock {
    /** Tiempo fuera de la app a partir del cual se vuelve a pedir la huella. */
    const val AWAY_MS = 2 * 60 * 1000L

    fun shouldLock(enabled: Boolean, firstOpen: Boolean, awayMs: Long): Boolean = enabled && (firstOpen || awayMs >= AWAY_MS)
}
