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
    /** Avisar un día antes de cada gasto fijo, a la misma hora del recordatorio. */
    val fixedNotice: Boolean = false,
    /** Avisar al acercarse a un límite y al llegar a él. */
    val budgetNotice: Boolean = false,
    /** Avisos de límites ya dados (ver BudgetNotices). */
    val budgetSeen: Set<String> = emptySet(),
    /** Ver los totales de Inicio y Ahorro en dólares. Solo cambia cómo se muestran. */
    val inDollars: Boolean = false,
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
            fixedNotice = prefs.getBoolean(FIXED, false),
            budgetNotice = prefs.getBoolean(BUDGET, false),
            budgetSeen = prefs.getStringSet(BUDGET_SEEN, null).orEmpty().toSet(),
            inDollars = prefs.getBoolean(DOLLARS, false),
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
            putBoolean(FIXED, next.fixedNotice)
            putBoolean(BUDGET, next.budgetNotice)
            putStringSet(BUDGET_SEEN, next.budgetSeen)
            putBoolean(DOLLARS, next.inDollars)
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
        const val FIXED = "aviso_fijos"
        const val BUDGET = "aviso_limites"
        const val BUDGET_SEEN = "limites_avisados"
        const val DOLLARS = "ver_en_dolares"
    }
}
