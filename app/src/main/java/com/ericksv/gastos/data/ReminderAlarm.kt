package com.ericksv.gastos.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.WorkManager
import com.ericksv.gastos.GastosApp
import com.ericksv.gastos.MainActivity
import com.ericksv.gastos.domain.Reminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Avisos de cada día, a la hora elegida: si no se anotó nada y qué gasto fijo toca mañana. Deja puesta la alarma siguiente.
 *
 * Es una alarma y no un trabajo de WorkManager porque Android retiene los trabajos de las apps que considera de uso raro,
 * y el aviso no salía hasta abrir la app.
 */
class ReminderAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as GastosApp
        val preferences = app.settings.state.value
        // Primero la siguiente, para que un fallo al avisar no corte la cadena. Android borra las alarmas al reiniciar
        // el teléfono, y al cambiar la hora hay que calcularla otra vez: para eso son las demás intenciones.
        schedule(app, preferences)
        if (intent.action != ACTION) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                notify(app, preferences, intent.getStringExtra(DAY))
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun notify(app: GastosApp, preferences: Preferences, day: String?) {
        val today = LocalDate.now()
        // Si se retrasó hasta pasada la medianoche, preguntar por "hoy" ya no viene al caso.
        val planned = day?.let(LocalDate::parse) ?: today
        val notices = Notices(app)
        if (preferences.reminder && planned == today && !app.repository.isNoted(today)) notices.reminder()
        val due = planned.plusDays(1)
        if (preferences.fixedNotice && due >= today) notices.fixed(app.repository.expensesDue(due), due == today, preferences.lock)
    }

    companion object {
        private const val ACTION = "com.ericksv.gastos.AVISOS"
        private const val DAY = "dia"

        /** Poner la alarma otra vez reemplaza la anterior, así que se puede llamar cuantas veces haga falta. */
        fun schedule(context: Context, preferences: Preferences) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val next = Reminder.nextRun(LocalDateTime.now(), preferences.reminderTime)
            val target = PendingIntent.getBroadcast(
                context, 0,
                Intent(context, ReminderAlarm::class.java).setAction(ACTION).putExtra(DAY, next.toLocalDate().toString()),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            if (!preferences.reminder && !preferences.fixedNotice) return alarms.cancel(target)
            val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, target)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, target)
            }
        }

        /** Quita el trabajo que dejaron las versiones 1.11 a 1.18, para no avisar dos veces. */
        fun removeOldWork(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork("recordatorio-diario")
        }
    }
}

/** Intención que abre la app directo en Anotar. */
fun Intent.wantsAdd() = getStringExtra(MainActivity.OPEN) == MainActivity.ADD
