package com.ericksv.gastos.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime

/** Preferencias de la persona. Todas empiezan apagadas. No viajan en las copias: son de este teléfono. */
data class Preferences(
    val reminder: Boolean = false,
    val reminderTime: LocalTime = LocalTime.of(20, 0),
    val lock: Boolean = false,
    /** Eligió "Usar sin cuenta de Google" en la bienvenida. */
    val skippedSignIn: Boolean = false,
    /** Último mes cuyas historias se vieron o se descartaron, en formato AAAA-MM. */
    val storySeen: String = "",
    /** Último día en que se celebró una meta de la racha (AAAA-MM-DD). */
    val streakParty: String = "",
)

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(
        Preferences(
            reminder = prefs.getBoolean(REMINDER, false),
            reminderTime = LocalTime.of(prefs.getInt(HOUR, 20), prefs.getInt(MINUTE, 0)),
            lock = prefs.getBoolean(LOCK, false),
            skippedSignIn = prefs.getBoolean(SKIPPED, false),
            storySeen = prefs.getString(STORY, null).orEmpty(),
            streakParty = prefs.getString(PARTY, null).orEmpty(),
        ),
    )
    val state = _state.asStateFlow()

    @Synchronized
    fun update(change: (Preferences) -> Preferences) {
        val next = change(_state.value)
        prefs.edit(commit = true) {
            putBoolean(REMINDER, next.reminder)
            putInt(HOUR, next.reminderTime.hour)
            putInt(MINUTE, next.reminderTime.minute)
            putBoolean(LOCK, next.lock)
            putBoolean(SKIPPED, next.skippedSignIn)
            putString(STORY, next.storySeen)
            putString(PARTY, next.streakParty)
        }
        _state.value = next
    }

    private companion object {
        const val REMINDER = "recordatorio"
        const val HOUR = "hora"
        const val MINUTE = "minuto"
        const val LOCK = "bloqueo"
        const val SKIPPED = "sin_cuenta"
        const val STORY = "historia_vista"
        const val PARTY = "racha_celebrada"
    }
}
