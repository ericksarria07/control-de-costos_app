package com.ericksv.gastos.ui

import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ericksv.gastos.GastosApp
import com.ericksv.gastos.data.AccountCopies
import com.ericksv.gastos.data.AccountException
import com.ericksv.gastos.data.AppSettings
import com.ericksv.gastos.data.Preferences
import com.ericksv.gastos.data.Backup
import com.ericksv.gastos.data.BackupFormat
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.data.CopyProblem
import com.ericksv.gastos.data.CopyStatus
import com.ericksv.gastos.data.CopyWorker
import com.ericksv.gastos.data.CurrencyExchange
import com.ericksv.gastos.data.GoogleAccess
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
import com.ericksv.gastos.domain.CategoryIcons
import com.ericksv.gastos.domain.CategoryMonth
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.MonthStory
import com.ericksv.gastos.domain.MonthValue
import com.ericksv.gastos.domain.StoryEntry
import com.ericksv.gastos.domain.Spending
import com.ericksv.gastos.domain.RemoteCopy
import com.ericksv.gastos.domain.Search
import com.ericksv.gastos.domain.Streak
import com.ericksv.gastos.domain.Welcome
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.distinctUntilChanged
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
    /** Gasto por categoría de los últimos meses, terminando en [month]. */
    val spending: List<CategoryMonth> = emptyList(),
    /** Gasto por categoría del mes anterior, hasta el día [comparedUntil]. */
    val previous: List<CategoryMonth> = emptyList(),
    val comparedUntil: Int = 31,
    val streak: Streak = Streak(),
    /** La persona eligió ver los totales en dólares. */
    val wantsDollars: Boolean = false,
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
    val spendHistory: List<MonthValue> = Spending.months(spending, month, HISTORY_MONTHS)
    val previousSpent = previous.sumOf { it.cents }
    val previousByCategory = Spending.byCategory(previous)
    /** Icono de cada categoría, elegido o adivinado por su nombre. */
    val icons: Map<Long, String> = categories.associate { it.id to CategoryIcons.of(it.name, it.icon, it.isIncome) }
    val names: Map<Long, String> = categories.associate { it.id to it.name }
    val spentByCategory: Map<Long, Long> = movements.filter { !it.isIncome }
        .groupBy { it.categoryId }.mapValues { (_, items) -> items.sumOf { it.amountCents } }

    fun money(cents: Long) = Money.format(cents)

    /** Sin una tasa guardada no hay con qué convertir: se ven en córdobas. */
    val inDollars = wantsDollars && rate != null

    /** Un total en la moneda elegida, al dólar oficial de hoy. */
    fun total(cents: Long): String = if (wantsDollars && rate != null) Money.format(Exchange.inDollars(cents, rate.value), usd = true) else money(cents)

    /** Todo el ahorro en la moneda elegida. Lo guardado en dólares se suma tal cual, sin convertirlo de ida y vuelta. */
    val savingsShown: String? = if (wantsDollars && rate != null) Money.format(savingsTotal.dollars + Exchange.inDollars(savingsTotal.cordobas, rate.value), usd = true)
    else savingsInCordobas?.let(::money)
}

/** Un movimiento o un cambio, con su texto ya preparado para buscar. */
data class SearchItem(
    val date: String, val text: String, val amounts: List<Long>,
    val movement: Movement? = null, val exchange: CurrencyExchange? = null,
)

/** [due]: lleva demasiado tiempo sin hacerse. */
enum class Feel { DONE, WARNING }

private const val HISTORY_MONTHS = 6

data class CopyInfo(val last: LocalDate? = null, val due: Boolean = false)

class AppViewModel(
    private val repo: Repository, private val copyStatus: CopyStatus,
    private val accountCopies: AccountCopies, private val settings: AppSettings, private val google: () -> GoogleAccess, private val stopCopies: () -> Unit,
) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val today = MutableStateFlow(LocalDate.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthState = combine(month, today) { m, d -> m to d }.flatMapLatest { (m, d) ->
        val until = Spending.comparedUntil(m, d)
        val basics = combine(
            repo.movements(m), repo.savings(m), repo.monthNets(m, HISTORY_MONTHS), repo.savingsTotal, repo.exchanges(m),
        ) { movements, savings, history, total, exchanges ->
            UiState(m, movements, savings = savings, history = history, savingsTotal = total, exchanges = exchanges)
        }
        val previous = m.minusMonths(1)
        combine(basics, repo.spending(m.minusMonths(HISTORY_MONTHS - 1L), m), repo.spending(previous, previous, until)) { data, spending, before ->
            data.copy(spending = spending, previous = before, comparedUntil = until)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val rate = today.flatMapLatest { repo.rate(it) }

    private val streak = combine(repo.notedDays, today) { days, day -> Streak.of(days, day) }

    private val money = combine(rate, settings.state.map { it.inDollars }.distinctUntilChanged()) { rate, dollars -> rate to dollars }

    val state = combine(monthState, repo.categories, repo.recurring, money, streak) { data, cats, rec, (rate, dollars), streak ->
        data.copy(categories = cats, recurring = rec, rate = rate, wantsDollars = dollars, streak = streak, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    /** Historias del mes que acaba de terminar, mientras toque ofrecerlas en Inicio. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val storyReady = combine(today, settings.state.map { it.storySeen }) { day, seen -> MonthStory.due(day, seen) }
        .distinctUntilChanged()
        .flatMapLatest { m -> if (m == null) flowOf(null) else storyOf(m) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private fun storyOf(m: YearMonth) = m.minusMonths(1).let { earlier ->
        combine(repo.movements(m), repo.savings(m), repo.spending(earlier, earlier)) { movements, savings, before ->
            MonthStory.of(
                m, movements.map { StoryEntry(it.date, it.amountCents, it.categoryId, it.isIncome) },
                before = before.sumOf { it.cents },
                saved = savings.sumOf { if (it.isWithdrawal) -it.amountCents else it.amountCents },
            )
        }
    }

    /** Historias abiertas a pantalla completa; null si están cerradas. */
    val story = MutableStateFlow<MonthStory?>(null)

    fun openStory() { story.value = storyReady.value }

    /** Al cerrarlas ya se vieron, así que la tarjeta se quita de Inicio. */
    fun closeStory() {
        story.value?.let { seen -> settings.update { it.copy(storySeen = seen.month.toString()) } }
        story.value = null
    }

    fun dismissStory() { storyReady.value?.let { ready -> settings.update { it.copy(storySeen = ready.month.toString()) } } }

    /** Meta de la racha que se está celebrando, en días; null si ninguna. */
    val party = MutableStateFlow<Int?>(null)

    fun closeParty() { party.value = null }

    /** "Hoy no gasté": el día cuenta para la racha aunque no haya nada que anotar. */
    fun noteNothing() = launchSafely {
        val day = LocalDate.now()
        repo.noteNothing(day)
        _feel.trySend(Feel.DONE)
        if (!celebrate(day)) _undos.trySend(Undo("Hoy ya cuenta para tu racha") { launchSafely { repo.undoNothing(day) } })
    }

    /** Si [day] completa una meta, la celebra una sola vez. */
    private suspend fun celebrate(day: LocalDate): Boolean {
        // La app pudo quedar abierta desde ayer.
        today.value = day
        val goal = Streak.of(repo.notedDays.first(), day).goal ?: return false
        if (settings.state.value.streakParty == day.toString()) return false
        settings.update { it.copy(streakParty = day.toString()) }
        // Deja que se cierre la pantalla de anotar.
        delay(450)
        party.value = goal
        return true
    }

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

    val preferences = settings.state
    fun showDollars(on: Boolean) = setPreferences { it.copy(inDollars = on) }
    fun setPreferences(change: (Preferences) -> Preferences) = settings.update(change)

    /** Última copia de Android, y si ninguna de las dos automáticas se ha hecho en mucho tiempo. */
    val copy = MutableStateFlow(CopyInfo())
    val account = copyStatus.account

    /** Mientras se habla con Google, los botones de la cuenta se desactivan. */
    val accountBusy = MutableStateFlow(false)

    /** Copias de la cuenta para elegir cuál recuperar; null si no se está eligiendo. */
    val accountList = MutableStateFlow<List<RemoteCopy>?>(null)
    private var restoringFromAccount = false

    /** Última copia de la cuenta, para mostrar su fecha en la bienvenida. */
    val latestCopy = MutableStateFlow<RemoteCopy?>(null)

    fun loadLatestCopy() = launchSafely {
        try {
            latestCopy.value = accountCopies.list().firstOrNull()
        } catch (_: AccountException) {
        } catch (_: IOException) {
        }
    }

    /** Revisa la copia más reciente y pide confirmar antes de reemplazar. */
    fun recoverLatest() = withAccount {
        val newest = accountCopies.list().firstOrNull() ?: return@withAccount say("Tu cuenta no tiene copias")
        pendingRestore.value = accountCopies.read(newest)
        restoringFromAccount = true
    }

    fun skipSignIn() = settings.update { it.copy(skippedSignIn = true) }

    val showWelcome = combine(account, settings.state) { a, s ->
        Welcome.shouldShow(signedIn = a.email != null, mustChoose = a.mustChoose, skipped = s.skippedSignIn)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Welcome.shouldShow(account.value.email != null, account.value.mustChoose, settings.state.value.skippedSignIn))

    fun signIn(open: (PendingIntent) -> Unit) = withAccount {
        when (val start = google().start()) {
            is GoogleAccess.Start.Ask -> open(start.window)
            is GoogleAccess.Start.Ready -> connect(start.token)
        }
    }

    fun signInAnswered(answer: Intent?) = withAccount {
        val token = google().finish(answer)
        if (token == null) say("No se inició sesión") else connect(token)
    }

    private suspend fun connect(token: String) {
        accountCopies.connect(token)
        if (!account.value.mustChoose) saveToAccountNow()
    }

    private suspend fun saveToAccountNow() {
        accountCopies.save()
        refreshCopyInfo()
        say("Copia guardada en tu cuenta")
    }

    fun saveToAccount() = withAccount { saveToAccountNow() }

    /** Se queda con lo del teléfono. Las copias anteriores de la cuenta no se borran. */
    fun keepPhone() = withAccount {
        accountCopies.chosen()
        saveToAccountNow()
    }

    fun signOut() {
        stopCopies()
        accountCopies.signOut()
    }

    fun openAccountList() = withAccount {
        val copies = accountCopies.list()
        if (copies.isEmpty()) say("Tu cuenta no tiene copias") else accountList.value = copies
    }

    fun closeAccountList() { accountList.value = null }

    fun readFromAccount(item: RemoteCopy) = withAccount {
        accountList.value = null
        pendingRestore.value = accountCopies.read(item)
        restoringFromAccount = true
    }

    private fun withAccount(block: suspend () -> Unit) {
        if (accountBusy.value) return
        accountBusy.value = true
        launchSafely {
            try {
                block()
            } catch (e: AccountException) {
                say(e.problem.message())
            } catch (_: IOException) {
                say(CopyProblem.WAITING.message())
            } finally {
                accountBusy.value = false
            }
        }
    }

    private suspend fun refreshCopyInfo() {
        val now = LocalDate.now()
        copy.value = withContext(Dispatchers.IO) {
            val last = copyStatus.last
            val newest = listOfNotNull(last, account.value.savedAt?.let(::localDate)).maxOrNull()
            CopyInfo(last, CopyReminder.isDue(newest, copyStatus.since(now), now))
        }
    }

    /** Se llama cada vez que la app vuelve a primer plano. */
    fun onAppOpened() {
        val now = LocalDate.now()
        if (month.value == YearMonth.from(today.value)) month.value = YearMonth.from(now)
        today.value = now
        launchSafely { refreshCopyInfo() }
        launchSafely { repo.officialRate(now) }
        launchSafely {
            val created = repo.generateRecurring()
            if (created == 1) say("Se anotó 1 movimiento fijo")
            if (created > 1) say("Se anotaron $created movimientos fijos")
        }
    }

    fun moveMonth(delta: Long) { month.value = month.value.plusMonths(delta) }
    fun showMonth(target: YearMonth) { month.value = target }

    /** Para que la pantalla vibre al guardar, borrar o pasar un límite. */
    private val _feel = Channel<Feel>(Channel.BUFFERED)
    val feel = _feel.receiveAsFlow()

    suspend fun movement(id: Long) = repo.movement(id)
    suspend fun exchange(id: Long) = repo.exchange(id)
    suspend fun officialRate(date: LocalDate) = repo.officialRate(date)
    suspend fun savedRate(date: LocalDate) = repo.savedRate(date)

    fun saveMovement(item: Movement, onSaved: () -> Unit, onFailed: () -> Unit) = launchSafely(onFailed) {
        val alert = repo.saveMovement(item)
        // Al anotar algo nuevo se muestra su mes; al editar, la persona sigue en el mes en que estaba.
        if (item.id == 0L) month.value = YearMonth.from(LocalDate.parse(item.date))
        onSaved()
        _feel.trySend(if (alert?.level == BudgetLevel.OVER) Feel.WARNING else Feel.DONE)
        if (alert == null) {
            say("Guardado")
        } else {
            val amounts = "${Money.format(alert.spentCents)} de ${Money.format(alert.limitCents)}"
            say(
                if (alert.level == BudgetLevel.OVER) "Llegaste al límite de ${alert.category}: $amounts"
                else "Te acercas al límite de ${alert.category}: $amounts",
            )
        }
        if (item.id == 0L) celebrate(LocalDate.now())
    }

    /** Aviso con botón Deshacer. */
    class Undo(val text: String, val undo: () -> Unit)
    private val _undos = Channel<Undo>(Channel.BUFFERED)
    val undos = _undos.receiveAsFlow()

    /** Borra desde la lista, con la opción de deshacer: vuelve tal cual, con el mismo identificador. */
    fun deleteWithUndo(item: Movement) = launchSafely {
        repo.deleteMovement(item)
        _feel.trySend(Feel.DONE)
        _undos.trySend(Undo(if (item.isIncome) "Ingreso borrado" else "Gasto borrado") { launchSafely { repo.restoreMovement(item) } })
    }

    fun deleteWithUndo(item: CurrencyExchange) = launchSafely {
        repo.deleteExchange(item)
        _feel.trySend(Feel.DONE)
        _undos.trySend(Undo("Cambio borrado") { launchSafely { repo.restoreExchange(item) } })
    }

    fun deleteMovement(item: Movement, onDeleted: () -> Unit) = launchSafely {
        repo.deleteMovement(item)
        _feel.trySend(Feel.DONE)
        onDeleted()
        say("Movimiento borrado")
    }

    fun saveExchange(item: CurrencyExchange, onSaved: () -> Unit, onFailed: () -> Unit) = launchSafely(onFailed) {
        repo.saveExchange(item)
        _feel.trySend(Feel.DONE)
        // Al anotar algo nuevo se muestra su mes; al editar, la persona sigue en el mes en que estaba.
        if (item.id == 0L) month.value = YearMonth.from(LocalDate.parse(item.date))
        onSaved()
        say("Cambio guardado")
        if (item.id == 0L) celebrate(LocalDate.now())
    }

    fun deleteExchange(item: CurrencyExchange, onDeleted: () -> Unit) = launchSafely {
        repo.deleteExchange(item)
        _feel.trySend(Feel.DONE)
        onDeleted()
        say("Cambio borrado")
    }

    fun saveSaving(item: Saving) = launchSafely {
        repo.saveSaving(item)
        _feel.trySend(Feel.DONE)
        say(if (item.isWithdrawal) "Retiro guardado" else "Ahorro guardado")
    }

    fun deleteSaving(item: Saving) = launchSafely {
        repo.deleteSaving(item)
        _feel.trySend(Feel.DONE)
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
        restoringFromAccount = false
        pendingRestore.value = withContext(Dispatchers.IO) {
            val stream = resolver.openInputStream(uri) ?: throw IOException("Sin acceso al archivo")
            BackupFormat.decode(stream.use { it.readBytes().decodeToString() })
        }
    }

    fun cancelRestore() { pendingRestore.value = null }

    fun restore(backup: Backup) = launchSafely {
        repo.restore(backup)
        if (restoringFromAccount) accountCopies.chosen()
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

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as GastosApp
                AppViewModel(app.repository, app.copyStatus, app.accountCopies, app.settings, { app.google }) { CopyWorker.cancel(app) }
            }
        }
    }
}
