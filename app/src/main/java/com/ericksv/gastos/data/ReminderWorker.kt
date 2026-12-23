package com.ericksv.gastos.data

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ericksv.gastos.GastosApp
import com.ericksv.gastos.MainActivity
import com.ericksv.gastos.domain.Reminder
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** Avisos de cada día, a la hora elegida: si no se anotó nada y qué gasto fijo toca mañana. Deja programado el siguiente. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as GastosApp
        val preferences = app.settings.state.value
        val today = LocalDate.now()
        // Android puede retrasarlo hasta pasada la medianoche; entonces preguntar por "hoy" ya no viene al caso.
        val planned = inputData.getString(DAY)?.let(LocalDate::parse) ?: today
        val notices = Notices(applicationContext)
        if (preferences.reminder && planned == today && !app.repository.isNoted(today)) notices.reminder()
        val due = planned.plusDays(1)
        if (preferences.fixedNotice && due >= today) notices.fixed(app.repository.expensesDue(due), due == today, preferences.lock)
        // Va detrás de este mismo trabajo: reemplazarlo lo cancelaría a medias.
        schedule(applicationContext, preferences, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        private const val NAME = "recordatorio-diario"
        private const val DAY = "dia"

        /**
         * Al abrir la app hay que usar KEEP: Android también la abre para ejecutar este trabajo, y reemplazarlo ahí
         * lo cancelaría justo antes de avisar. REPLACE es solo para cuando la persona cambia sus ajustes.
         */
        fun schedule(context: Context, preferences: Preferences, policy: ExistingWorkPolicy) {
            val work = WorkManager.getInstance(context)
            if (!preferences.reminder && !preferences.fixedNotice) return run { work.cancelUniqueWork(NAME) }
            val now = LocalDateTime.now()
            val next = Reminder.nextRun(now, preferences.reminderTime)
            val request = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(Duration.between(now, next))
                .setInputData(workDataOf(DAY to next.toLocalDate().toString())).build()
            work.enqueueUniqueWork(NAME, policy, request)
        }
    }
}

/** Intención que abre la app directo en Anotar. */
fun Intent.wantsAdd() = getStringExtra(MainActivity.OPEN) == MainActivity.ADD
