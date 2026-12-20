package com.ericksv.gastos.domain

import java.text.Normalizer

object Search {
    private val marks = Regex("\\p{Mn}+")
    private val number = Regex("[0-9]+(\\.[0-9]{0,2})?")

    /** Minúsculas y sin tildes: "Café" y "cafe" quedan iguales. */
    fun normalize(text: String): String =
        marks.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()

    /** Cada palabra de [query] debe aparecer en [normalizedText] o coincidir con algún monto. */
    fun matches(query: String, normalizedText: String, amounts: List<Long>): Boolean =
        normalize(query).split(' ').filter { it.isNotBlank() }
            .all { word -> word in normalizedText || amounts.any { matchesAmount(word, it) } }

    /** "450" encuentra 450 y 450.50; "450.5" solo los que empiezan así. Acepta símbolo y miles. */
    private fun matchesAmount(word: String, cents: Long): Boolean {
        val typed = word.removePrefix("us$").removePrefix("c$").removePrefix("$")
        if (typed.isEmpty()) return false
        if (Money.parse(typed) == cents) return true
        val plain = typed.replace(",", "")
        if (!number.matches(plain)) return false
        return if ('.' in plain) "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}".startsWith(plain)
        else plain.trimStart('0') == (cents / 100).toString()
    }
}
