package com.ericksv.gastos.data

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDate

/** Fecha de la última copia automática. No viaja en la copia, para que otro teléfono no muestre una fecha ajena. */
class CopyStatus(context: Context) {
    private val prefs = context.getSharedPreferences("copia", Context.MODE_PRIVATE)

    /** Última vez que la app entregó sus datos a Android; él se encarga de subirlos. */
    val last: LocalDate? get() = read(LAST)

    /** Desde cuándo se espera la primera copia. */
    fun since(today: LocalDate): LocalDate = read(SINCE) ?: today.also { prefs.edit { putString(SINCE, it.toString()) } }

    fun markDone(today: LocalDate) = prefs.edit(commit = true) { putString(LAST, today.toString()) }

    private fun read(key: String) = prefs.getString(key, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private companion object {
        const val LAST = "ultima"
        const val SINCE = "desde"
    }
}
