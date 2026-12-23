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
import com.ericksv.gastos.MainActivity
import com.ericksv.gastos.R
import com.ericksv.gastos.domain.BudgetLevel
import com.ericksv.gastos.domain.Budgets
import com.ericksv.gastos.domain.Money

/** Los avisos de la app. Con el bloqueo activado no muestran montos, igual que el widget. */
class Notices(private val context: Context) {
    fun reminder() = show(
        REMINDER, "Recordatorio diario", "Te recuerda anotar tus gastos si ese día no anotaste nada.", 1,
        "¿Anotaste tus gastos de hoy?", "Toca para anotar lo que gastaste.", MainActivity.openAdd(context),
    )

    /** [today]: el aviso se retrasó y el pago ya es hoy. */
    fun fixed(items: List<Recurring>, today: Boolean, hideAmounts: Boolean) {
        if (items.isEmpty()) return
        val day = if (today) "Hoy" else "Mañana"
        fun amount(item: Recurring) = Money.format(item.amountCents, item.inUsd)
        val title = if (items.size == 1) "$day toca pagar ${items[0].name}" else "$day tocan ${items.size} gastos fijos"
        val text = when {
            items.size > 1 -> items.joinToString { if (hideAmounts) it.name else "${it.name} (${amount(it)})" }
            hideAmounts -> "Se anota solo cuando abras la app ese día."
            else -> "${amount(items[0])}. Se anota solo cuando abras la app ese día."
        }
        show(FIXED, "Gastos fijos", "Te avisa un día antes de cada gasto fijo.", 2, title, text, open())
    }

    fun budget(alert: BudgetAlert, hideAmounts: Boolean) = show(
        BUDGET, "Límites", "Te avisa al llegar al 80 % y al 100 % del límite de una categoría.", BUDGET_ID + alert.categoryId.toInt(),
        if (alert.level == BudgetLevel.OVER) "Llegaste al límite de ${alert.category}" else "Te acercas al límite de ${alert.category}",
        if (hideAmounts) "Llevas el ${Budgets.percent(alert.spentCents, alert.limitCents)} % este mes."
        else "Llevas ${Money.format(alert.spentCents)} de ${Money.format(alert.limitCents)} este mes.",
        open(),
    )

    private fun open() = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    private fun show(channel: String, name: String, about: String, id: Int, title: String, text: String, target: Intent) {
        if (!allowed(context)) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, name, NotificationManager.IMPORTANCE_DEFAULT).apply { description = about },
        )
        // Cada aviso con su propio número: si lo compartieran, Android abriría lo mismo desde todos.
        val tap = PendingIntent.getActivity(context, id, target, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(tap).setAutoCancel(true).build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }

    companion object {
        private const val REMINDER = "recordatorio"
        private const val FIXED = "gastos-fijos"
        private const val BUDGET = "limites"
        private const val BUDGET_ID = 1000

        fun allowed(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }
}
