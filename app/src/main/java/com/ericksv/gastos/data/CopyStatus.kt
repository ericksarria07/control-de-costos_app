package com.ericksv.gastos.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** Estado de las copias automáticas. No viaja en ellas, para que otro teléfono no muestre datos ajenos. */
class CopyStatus(context: Context) : AccountMemory {
    private val prefs = context.getSharedPreferences("copia", Context.MODE_PRIVATE)

    private val _account = MutableStateFlow(
        prefs.getString(ACCOUNT, null)?.let { runCatching { Json.decodeFromString<AccountState>(it) }.getOrNull() } ?: AccountState(),
    )
    override val account = _account.asStateFlow()

    @Synchronized
    override fun updateAccount(change: (AccountState) -> AccountState) {
        val state = change(_account.value)
        prefs.edit(commit = true) { putString(ACCOUNT, Json.encodeToString(state)) }
        _account.value = state
    }

    /** Última vez que la app entregó sus datos a Android; él se encarga de subirlos. */
    val last: LocalDate? get() = read(LAST)

    /** Desde cuándo se espera la primera copia. */
    fun since(today: LocalDate): LocalDate = read(SINCE) ?: today.also { prefs.edit { putString(SINCE, it.toString()) } }

    fun markDone(today: LocalDate) = prefs.edit(commit = true) { putString(LAST, today.toString()) }

    private fun read(key: String) = prefs.getString(key, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private companion object {
        const val ACCOUNT = "cuenta"
        const val LAST = "ultima"
        const val SINCE = "desde"
    }
}
