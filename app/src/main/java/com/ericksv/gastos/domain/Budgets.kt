package com.ericksv.gastos.domain

enum class BudgetLevel { OK, NEAR, OVER }

object Budgets {
    /** NEAR desde el 80 % y OVER desde el 100 %. */
    fun level(spentCents: Long, limitCents: Long): BudgetLevel = when {
        limitCents <= 0 -> BudgetLevel.OK
        spentCents >= limitCents -> BudgetLevel.OVER
        spentCents * 100 >= limitCents * 80 -> BudgetLevel.NEAR
        else -> BudgetLevel.OK
    }

    fun percent(spentCents: Long, limitCents: Long): Int =
        if (limitCents <= 0) 0 else (spentCents * 100 / limitCents).coerceAtMost(9999).toInt()
}
