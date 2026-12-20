package com.ericksv.gastos.domain

/**
 * Reparto de los ingresos del mes para el anillo. [saved] y [free] son fracciones de 0 a 1 de lo
 * ingresado: lo que ya se guardó y lo que sobra sin guardar. El resto es lo gastado.
 */
data class SavingsShare(val saved: Float, val free: Float, val percent: Int, val pendingCents: Long) {
    companion object {
        fun of(income: Long, spent: Long, savedCents: Long): SavingsShare {
            val left = (income - spent).coerceAtLeast(0)
            val pending = (left - savedCents).coerceAtLeast(0)
            if (income <= 0) return SavingsShare(0f, 0f, 0, pending)
            return SavingsShare(
                saved = ((left - pending).toDouble() / income).toFloat(),
                free = (pending.toDouble() / income).toFloat(),
                percent = (left * 100 / income).toInt(),
                pendingCents = pending,
            )
        }
    }
}
