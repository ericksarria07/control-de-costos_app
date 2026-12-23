package com.ericksv.gastos

import android.app.Application
import androidx.glance.appwidget.updateAll
import androidx.work.ExistingWorkPolicy
import com.ericksv.gastos.data.AccountCopies
import com.ericksv.gastos.data.AppSettings
import com.ericksv.gastos.data.Notices
import com.ericksv.gastos.data.ReminderWorker
import com.ericksv.gastos.domain.BudgetNotices
import com.ericksv.gastos.widget.SummaryWidget
import com.ericksv.gastos.data.BancoCentral
import com.ericksv.gastos.data.CopyStatus
import com.ericksv.gastos.data.CopyWorker
import com.ericksv.gastos.data.DriveCopies
import com.ericksv.gastos.data.GastosDatabase
import com.ericksv.gastos.data.GoogleAccess
import com.ericksv.gastos.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import java.time.YearMonth

class GastosApp : Application() {
    val copyStatus by lazy { CopyStatus(this) }
    val settings by lazy { AppSettings(this) }
    val repository by lazy { Repository(GastosDatabase.open(this), BancoCentral) }
    val google by lazy { GoogleAccess(this) { copyStatus.account.value.email } }
    val accountCopies by lazy {
        AccountCopies(
            copyStatus, { token -> DriveCopies(if (token == null) google else GoogleAccess.Fresh(token)) }, repository::exportBackup,
        )
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Con la sesión iniciada, cualquier cambio en los datos programa una copia. Si no cambió nada, no se sube.
        val active = copyStatus.account.map { if (it.active) it.session else null }.distinctUntilChanged()
        scope.launch {
            combine(active, repository.changes) { session, _ -> session }.collect { if (it != null) CopyWorker.schedule(this@GastosApp) }
        }
        // Al abrir la app solo se programa si faltaba; al cambiar un ajuste, se programa de nuevo.
        scope.launch {
            settings.state.distinctUntilChangedBy { Triple(it.reminder, it.fixedNotice, it.reminderTime) }.withIndex().collect { (i, it) ->
                ReminderWorker.schedule(this@GastosApp, it, if (i == 0) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE)
            }
        }
        // Los límites se revisan con cada cambio en los datos, también cuando un gasto fijo se anota solo.
        scope.launch {
            var on = settings.state.value.budgetNotice
            combine(repository.changes, settings.state.map { it.budgetNotice }.distinctUntilChanged()) { _, enabled -> enabled }.collect {
                val justEnabled = it && !on
                on = it
                if (it) checkBudgets(quiet = justEnabled)
            }
        }
        // El widget se actualiza con cada cambio en los datos y al activar o quitar la huella.
        scope.launch {
            combine(repository.changes, settings.state.map { it.lock }.distinctUntilChanged()) { _, _ -> }.collect {
                try {
                    SummaryWidget().updateAll(this@GastosApp)
                } catch (_: Exception) {
                }
            }
        }
    }

    /** [quiet] al activar el aviso: lo que ya estaba pasado no es noticia. */
    private suspend fun checkBudgets(quiet: Boolean) {
        val month = YearMonth.now()
        val alerts = repository.budgetAlerts(month)
        val levels = alerts.associate { it.categoryId to it.level }
        val preferences = settings.state.value
        val seen = BudgetNotices.remember(preferences.budgetSeen, month.toString(), levels)
        if (seen == preferences.budgetSeen) return
        settings.update { it.copy(budgetSeen = seen) }
        if (quiet) return
        val fresh = BudgetNotices.fresh(preferences.budgetSeen, month.toString(), levels)
        alerts.filter { it.categoryId in fresh }.forEach { Notices(this).budget(it, preferences.lock) }
    }
}
