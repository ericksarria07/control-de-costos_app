package com.ericksv.gastos.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ericksv.gastos.GastosApp
import com.ericksv.gastos.MainActivity
import com.ericksv.gastos.R
import com.ericksv.gastos.domain.Reminder
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** Recordatorio diario: avisa solo si ese día no se anotó nada, y deja programado el del día siguiente. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as GastosApp
        val preferences = app.settings.state.value
        if (preferences.reminder && !app.repository.anythingOn(LocalDate.now())) notify(applicationContext)
        schedule(applicationContext, preferences)
        return Result.success()
    }

    companion object {
        private const val NAME = "recordatorio-diario"
        private const val CHANNEL = "recordatorio"
        private const val ID = 1

        fun schedule(context: Context, preferences: Preferences) {
            val work = WorkManager.getInstance(context)
            if (!preferences.reminder) return run { work.cancelUniqueWork(NAME) }
            val now = LocalDateTime.now()
            val wait = Duration.between(now, Reminder.nextRun(now, preferences.reminderTime))
            val request = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(wait).build()
            work.enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, request)
        }

        fun canNotify(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

        private fun notify(context: Context) {
            if (!canNotify(context)) return
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Recordatorio diario", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Te recuerda anotar tus gastos si ese día no anotaste nada."
                },
            )
            val open = PendingIntent.getActivity(
                context, 0, MainActivity.openAdd(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("¿Anotaste tus gastos de hoy?")
                .setContentText("Toca para anotar lo que gastaste.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            try {
                NotificationManagerCompat.from(context).notify(ID, notification)
            } catch (_: SecurityException) {
            }
        }
    }
}

/** Intención que abre la app directo en Anotar. */
fun Intent.wantsAdd() = getStringExtra(MainActivity.OPEN) == MainActivity.ADD
