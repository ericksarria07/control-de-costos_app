package com.ericksv.gastos.domain

/** Copia guardada en la cuenta. [session] cambia cada vez que se inicia sesión. */
data class RemoteCopy(val id: String, val createdTime: String, val day: String, val session: String, val hash: String)

object CopyHistory {
    const val DAYS = 10

    /**
     * Copias que sobran: queda la última de cada día, solo de los [DAYS] días más recientes.
     * Se separan por sesión para que un teléfono recién conectado nunca borre la copia buena de ese mismo día.
     */
    fun surplus(copies: List<RemoteCopy>): List<RemoteCopy> {
        val days = copies.map { it.day }.distinct().sortedDescending().take(DAYS).toSet()
        val keep = copies.filter { it.day in days }.groupBy { it.session to it.day }
            .map { (_, items) -> items.maxBy { it.createdTime }.id }.toSet()
        return copies.filter { it.id !in keep }
    }
}
