package com.ericksv.gastos.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ericksv.gastos.GastosApp
import com.ericksv.gastos.data.Backup
import com.ericksv.gastos.data.BackupFormat
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.data.CopyStatus
import com.ericksv.gastos.data.CurrencyExchange
import com.ericksv.gastos.data.InvalidBackupException
import com.ericksv.gastos.data.MonthNet
import com.ericksv.gastos.data.Movement
import com.ericksv.gastos.data.NotEnoughSavingsException
import com.ericksv.gastos.data.Rate
import com.ericksv.gastos.data.Recurring
import com.ericksv.gastos.data.Repository
import com.ericksv.gastos.data.Saving
import com.ericksv.gastos.data.SavingsTotal
import com.ericksv.gastos.domain.BudgetLevel
import com.ericksv.gastos.domain.CopyReminder
import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.Search
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

data class UiState(
    val month: YearMonth = YearMonth.now(),
    val movements: List<Movement> = emptyList(),
    val categories: List<Category> = emptyList(),
    val recurring: List<Recurring> = emptyList(),
    val rate: Rate? = null,
    val savings: List<Saving> = emptyList(),
    val history: List<MonthNet> = emptyList(),
    val savingsTotal: SavingsTotal = SavingsTotal(),
    val exchanges: List<CurrencyExchange> = emptyList(),
    val loaded: Boolean = false,
) {
    val income = movements.filter { it.isIncome }.sumOf { it.amountCents }
    val spent = movements.filter { !it.isIncome }.sumOf { it.amountCents }
    val balance = income - spent

    /** Guardado menos retirado en el mes; puede ser negativo. */
    val saved = savings.sumOf { if (it.isWithdrawal) -it.amountCents else it.amountCents }

    /** Todo el ahorro en córdobas, con el dólar a la tasa de hoy. Null si hay dólares y no se conoce la tasa. */
    val savingsInCordobas: Long? = if (savingsTotal.dollars == 0L) savingsTotal.cordobas
    else rate?.let { Exchange.toCordobas(savingsTotal.dollars, it.value) }?.plus(savingsTotal.cordobas)
    private val dollars = movements.filter { it.usdCents != null }
    val hasDollars = dollars.isNotEmpty() || exchanges.isNotEmpty()

    // Los cambios pasan dinero de una moneda a la otra; por eso solo aparecen aquí y no en [balance].
    val dollarBalance = dollars.sumOf { (it.usdCents ?: 0) * if (it.isIncome) 1 else -1 } +
        exchanges.sumOf { if (it.toCordobas) -it.usdCents else it.usdCents }
    val cordobaBalance = movements.filter { it.usdCents == null }.sumOf { it.amountCents * if (it.isIncome) 1 else -1 } +
        exchanges.sumOf { if (it.toCordobas) it.cordobaCents else -it.cordobaCents }
    val names: Map<Long, String> = categories.associate { it.id to it.name }
    val spentByCategory: Map<Long, Long> = movements.filter { !it.isIncome }
        .groupBy { it.categoryId }.mapValues { (_, items) -> items.sumOf { it.amountCents } }

    fun money(cents: Long) = Money.format(cents)
}

/** Un movimiento o un cambio, con su texto ya preparado para buscar. */
data class SearchItem(
    val date: String, val text: String, val amounts: List<Long>,
    val movement: Movement? = null, val exchange: CurrencyExchange? = null,
)

/** [due]: lleva demasiado tiempo sin hacerse. */
data class CopyInfo(val last: LocalDate? = null, val due: Boolean = false)

class AppViewModel(private val repo: Repository, private val copyStatus: CopyStatus) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val today = MutableStateFlow(LocalDate.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthState = month.flatMapLatest { m ->
        combine(
            repo.movements(m), repo.savings(m), repo.monthNets(m, HISTORY_MONTHS), repo.savingsTotal, repo.exchanges(m),
        ) { movements, savings, history, total, exchanges ->
            UiState(m, movements, savings = savings, history = history, savingsTotal = total, exchanges = exchanges)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val rate = today.flatMapLatest { repo.rate(it) }

    val state = combine(monthState, repo.categories, repo.recurring, rate) { data, cats, rec, rate ->
        data.copy(categories = cats, recurring = rec, rate = rate, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    /** Todo lo anotado, del más reciente al más antiguo. Solo se prepara mientras se busca; null hasta que esté listo. */
    val searchItems = combine(repo.everyMovement, repo.everyExchange, repo.categories) { movements, exchanges, categories ->
        val names = categories.associate { it.id to it.name }
        val items = movements.sortedByDescending { it.id }.map {
            SearchItem(
                it.date, Search.normalize("${names[it.categoryId].orEmpty()} ${it.note}"),
                listOfNotNull(it.amountCents, it.usdCents), movement = it,
            )
        } + exchanges.sortedByDescending { it.id }.map {
            SearchItem(it.date, Search.normalize("Cambio ${it.note}"), listOf(it.usdCents, it.cordobaCents), exchange = it)
        }
        items.sortedByDescending { it.date }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Copia ya validada, a la espera de que la persona confirme. */
    val pendingRestore = MutableStateFlow<Backup?>(null)

    /** Copia automática de Android. */
    val copy = MutableStateFlow(CopyInfo())

    /** Se llama cada vez que la app vuelve a primer plano. */
    fun onAppOpened() {
        val now = LocalDate.now()
        if (month.value == YearMonth.from(today.value)) month.value = YearMonth.from(now)
        today.value = now
        launchSafely {
            copy.value = withContext(Dispatchers.IO) {
                val last = copyStatus.last
                CopyInfo(last, CopyReminder.isDue(last, copyStatus.since(now), now))
            }
        }
        launchSafely { repo.officialRate(now) }
        launchSafely {
            val created = repo.generateRecurring()
            if (created == 1) say("Se anotó 1 gasto fijo")
            if (created > 1) say("Se anotaron $created gastos fijos")
        }
    }

    fun moveMonth(delta: Long) { month.value = month.value.plusMonths(delta) }

    suspend fun movement(id: Long) = repo.movement(id)
    suspend fun exchange(id: Long) = repo.exchange(id)
    suspend fun officialRate(date: LocalDate) = repo.officialRate(date)
    suspend fun savedRate(date: LocalDate) = repo.savedRate(date)

    fun saveMovement(item: Movement, onSaved: () -> Unit, onFailed: () -> Unit) = launchSafely(onFailed) {
        val alert = repo.saveMovement(item)
        month.value = YearMonth.from(LocalDate.parse(item.date))
        onSaved()
        if (alert == null) {
            say("Guardado")
        } else {
            val amounts = "${Money.format(alert.spentCents)} de ${Money.format(alert.limitCents)}"
            say(
                if (alert.level == BudgetLevel.OVER) "Llegaste al límite de ${alert.category}: $amounts"
                else "Te acercas al límite de ${alert.category}: $amounts",
            )
        }
    }

    fun deleteMovement(item: Movement, onDeleted: () -> Unit) = launchSafely {
        repo.deleteMovement(item)
        onDeleted()
        say("Movimiento borrado")
    }

    fun saveExchange(item: CurrencyExchange, onSaved: () -> Unit, onFailed: () -> Unit) = launchSafely(onFailed) {
        repo.saveExchange(item)
        month.value = YearMonth.from(LocalDate.parse(item.date))
        onSaved()
        say("Cambio guardado")
    }

    fun deleteExchange(item: CurrencyExchange, onDeleted: () -> Unit) = launchSafely {
        repo.deleteExchange(item)
        onDeleted()
        say("Cambio borrado")
    }

    fun saveSaving(item: Saving) = launchSafely {
        repo.saveSaving(item)
        say(if (item.isWithdrawal) "Retiro guardado" else "Ahorro guardado")
    }

    fun deleteSaving(item: Saving) = launchSafely {
        repo.deleteSaving(item)
        say(if (item.isWithdrawal) "Retiro borrado" else "Ahorro borrado")
    }

    fun setBudget(item: Category, cents: Long?) = launchSafely { repo.saveCategory(item.copy(budgetCents = cents)) }

    fun saveCategory(item: Category) = launchSafely {
        // Crear una con el nombre de otra archivada la recupera, junto con su historial.
        val archived = state.value.categories.firstOrNull {
            it.archived && it.isIncome == item.isIncome && it.name.equals(item.name, ignoreCase = true)
        }
        repo.saveCategory(if (item.id == 0L && archived != null) archived.copy(archived = false) else item)
    }

    fun removeCategory(item: Category) = launchSafely {
        val archived = repo.removeCategory(item)
        say(if (archived) "${item.name} ya no aparecerá, pero su historial se conserva" else "Categoría borrada")
    }

    fun saveRecurring(item: Recurring) = launchSafely { repo.saveRecurring(item) }
    fun deleteRecurring(item: Recurring) = launchSafely { repo.deleteRecurring(item) }
    fun setRecurringActive(item: Recurring, active: Boolean) =
        launchSafely { repo.setRecurringActive(item, active) }

    fun export(resolver: ContentResolver, uri: Uri) = launchSafely {
        val text = repo.exportBackup()
        withContext(Dispatchers.IO) {
            val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Sin acceso al archivo")
            stream.use { it.write(text.toByteArray()) }
        }
        say("Copia guardada")
    }

    fun readBackup(resolver: ContentResolver, uri: Uri) = launchSafely {
        pendingRestore.value = withContext(Dispatchers.IO) {
            val stream = resolver.openInputStream(uri) ?: throw IOException("Sin acceso al archivo")
            BackupFormat.decode(stream.use { it.readBytes().decodeToString() })
        }
    }

    fun cancelRestore() { pendingRestore.value = null }

    fun restore(backup: Backup) = launchSafely {
        repo.restore(backup)
        say("Copia restaurada")
    }

    private fun say(text: String) { _messages.trySend(text) }

    private fun launchSafely(onFailed: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: InvalidBackupException) {
                say(e.message.orEmpty())
            } catch (e: NotEnoughSavingsException) {
                say(e.message.orEmpty())
            } catch (_: Exception) {
                onFailed()
                say("No se pudo completar. Tus datos anteriores siguen guardados.")
            }
        }
    }

    companion object {
        private const val HISTORY_MONTHS = 6

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as GastosApp
                AppViewModel(app.repository, app.copyStatus)
            }
        }
    }
}
