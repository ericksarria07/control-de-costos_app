package com.ericksv.gastos.domain

/** Decide qué límites merecen un aviso: cada nivel de cada categoría avisa una sola vez al mes. */
object BudgetNotices {
    private fun key(month: String, id: Long, level: BudgetLevel) = "$month|$id|$level"

    /** Lo ya avisado, contando [now]: los niveles actuales por categoría. Lo de otros meses se olvida. */
    fun remember(seen: Set<String>, month: String, now: Map<Long, BudgetLevel>): Set<String> =
        seen.filter { it.startsWith("$month|") }.toSet() + now.filterValues { it != BudgetLevel.OK }.flatMap { (id, level) ->
            // Quien ya llegó al límite no necesita después el aviso de que se acercaba.
            listOfNotNull(key(month, id, BudgetLevel.NEAR), key(month, id, BudgetLevel.OVER).takeIf { level == BudgetLevel.OVER })
        }

    /** Categorías que cruzaron un nivel del que aún no se avisó. */
    fun fresh(seen: Set<String>, month: String, now: Map<Long, BudgetLevel>): Set<Long> =
        now.filter { (id, level) -> level != BudgetLevel.OK && key(month, id, level) !in seen }.keys
}
