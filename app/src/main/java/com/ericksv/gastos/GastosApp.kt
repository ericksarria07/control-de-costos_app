package com.ericksv.gastos

import android.app.Application
import androidx.glance.appwidget.updateAll
import com.ericksv.gastos.data.AccountCopies
import com.ericksv.gastos.data.AppSettings
import com.ericksv.gastos.data.ReminderWorker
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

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
        // El recordatorio se reprograma al abrir la app y cada vez que cambia su ajuste.
        scope.launch { settings.state.collect { ReminderWorker.schedule(this@GastosApp, it) } }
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
}
