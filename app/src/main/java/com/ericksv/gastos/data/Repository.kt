package com.ericksv.gastos.data

import androidx.room.withTransaction
import com.ericksv.gastos.domain.CategoryMonth
import com.ericksv.gastos.domain.BudgetLevel
import com.ericksv.gastos.domain.Budgets
import com.ericksv.gastos.domain.EntryDate
import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.Recurrence
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

/** Aviso que se muestra al guardar un gasto que cruza el 80 % o el 100 % del presupuesto. */
data class BudgetAlert(val categoryId: Long, val category: String, val level: BudgetLevel, val spentCents: Long, val limitCents: Long)

/** Guardar, editar o borrar dejaría el ahorro en negativo. */
class NotEnoughSavingsException : Exception("No alcanza: los retiros serían más que lo ahorrado en esa moneda.")

class Repository(private val db: GastosDatabase, private val rates: RateSource) {
    private val dao = db.dao()
    private val fetching = Mutex()

    val categories: Flow<List<Category>> = dao.categories()
    val recurring: Flow<List<Recurring>> = dao.recurring()

    /** Los de todos los meses, para buscar. */
    val everyMovement: Flow<List<Movement>> = dao.everyMovement()
    val everyExchange: Flow<List<CurrencyExchange>> = dao.everyExchange()

    /** La tasa guardada más cercana a [date], que se actualiza sola al descargar otra. */
    fun rate(date: LocalDate): Flow<Rate?> = dao.nearestRateFlow(date.toString())

    /** Avisa al empezar y cada vez que cambia algo que entra en las copias. */
    val changes: Flow<Set<String>> =
        db.invalidationTracker.createFlow("categories", "movements", "recurring", "savings", "exchanges", "noted_days")

    suspend fun savedRate(date: LocalDate): Rate? = dao.nearestRate(date.toString())

    /** Tasa oficial del día. Sin conexión devuelve la más cercana guardada, o null si no hay ninguna. */
    suspend fun officialRate(date: LocalDate): Rate? {
        fetching.withLock {
            if (dao.rate(date.toString()) == null) {
                try {
                    dao.insertRates(rates.month(YearMonth.from(date)))
                } catch (_: IOException) {
                    // Sin conexión o servicio caído: se usa lo guardado.
                }
            }
        }
        return savedRate(date)
    }

    fun movements(month: YearMonth): Flow<List<Movement>> =
        dao.movements(month.atDay(1).toString(), month.atEndOfMonth().toString())

    fun savings(month: YearMonth): Flow<List<Saving>> =
        dao.savings(month.atDay(1).toString(), month.atEndOfMonth().toString())

    /** Días que cuentan para la racha (AAAA-MM-DD). */
    val notedDays: Flow<List<String>> = dao.notedDays()

    suspend fun isNoted(date: LocalDate): Boolean = dao.isNoted(date.toString())

    /** Cuenta un día en que no se gastó nada. No pisa uno en que ya se anotó algo. */
    suspend fun noteNothing(date: LocalDate) { dao.insertNothing(NotedDay(date.toString(), noSpending = true)) }

    /** No hace nada si entretanto se anotó algo. */
    suspend fun undoNothing(date: LocalDate) = dao.undoNothing(date.toString())

    /** Solo cuenta lo nuevo con fecha de hoy: ni lo atrasado, ni editar, ni lo fijo que se anota solo. */
    private suspend fun noteDay(id: Long, date: String, today: LocalDate) {
        if (id == 0L && date == today.toString()) dao.insertNoted(listOf(NotedDay(date)))
    }

    /** Gasto por categoría entre el primer día de [first] y el día [untilDay] de [last]. */
    fun spending(first: YearMonth, last: YearMonth, untilDay: Int = 31): Flow<List<CategoryMonth>> =
        dao.spending(first.atDay(1).toString(), last.atDay(minOf(untilDay, last.lengthOfMonth())).toString())

    /** Ingresos menos gastos de cada mes, terminando en [last]. Los meses sin movimientos van en cero. */
    fun monthNets(last: YearMonth, count: Int): Flow<List<MonthNet>> {
        val months = (count - 1 downTo 0).map { last.minusMonths(it.toLong()) }
        return dao.monthNets(months.first().atDay(1).toString(), last.atEndOfMonth().toString()).map { rows ->
            val nets = rows.associate { it.month to it.net }
            months.map { MonthNet(it.toString(), nets[it.toString()] ?: 0) }
        }
    }

    fun exchanges(month: YearMonth): Flow<List<CurrencyExchange>> =
        dao.exchanges(month.atDay(1).toString(), month.atEndOfMonth().toString())

    suspend fun exchange(id: Long): CurrencyExchange? = dao.exchange(id)

    suspend fun saveExchange(item: CurrencyExchange, today: LocalDate = LocalDate.now()) {
        requireNotNull(Exchange.effectiveRate(item.usdCents, item.cordobaCents))
        requireDate(item.date, today)
        db.withTransaction {
            if (item.id == 0L) dao.insert(item) else dao.update(item)
            noteDay(item.id, item.date, today)
        }
    }

    suspend fun deleteExchange(item: CurrencyExchange) = dao.delete(item)

    /** Devuelve tal cual un cambio borrado, con su mismo identificador. */
    suspend fun restoreExchange(item: CurrencyExchange) { dao.insert(item) }

    val savingsTotal: Flow<SavingsTotal> = dao.savingsTotalFlow()

    suspend fun saveSaving(item: Saving, today: LocalDate = LocalDate.now()) {
        requireAmounts(item.amountCents, item.usdCents, item.rate)
        requireDate(item.date, today)
        changeSavings { if (item.id == 0L) dao.insert(item) else dao.update(item) }
    }

    suspend fun deleteSaving(item: Saving) = changeSavings { dao.delete(item) }

    /** Si el total quedara en negativo, se deshace el cambio. */
    private suspend fun changeSavings(change: suspend () -> Unit) = db.withTransaction {
        change()
        val total = dao.savingsTotal()
        if (total.cordobas < 0 || total.dollars < 0) throw NotEnoughSavingsException()
    }

    private fun requireDate(date: String, today: LocalDate) = require(EntryDate.isAllowed(LocalDate.parse(date), today))

    private fun requireAmounts(cents: Long, usdCents: Long?, rate: Long?) {
        require(cents in 1..Money.MAX_CENTS)
        require(usdCents?.let { Exchange.toCordobas(it, requireNotNull(rate)) == cents } ?: true)
    }

    suspend fun movement(id: Long): Movement? = dao.movement(id)

    suspend fun saveMovement(item: Movement, today: LocalDate = LocalDate.now()): BudgetAlert? = db.withTransaction {
        requireAmounts(item.amountCents, item.usdCents, item.rate)
        requireDate(item.date, today)
        val month = YearMonth.from(LocalDate.parse(item.date))
        val before = spent(item.categoryId, month)
        if (item.id == 0L) dao.insert(item) else dao.update(item)
        noteDay(item.id, item.date, today)
        if (item.isIncome) return@withTransaction null

        val category = dao.category(item.categoryId) ?: return@withTransaction null
        val limit = category.budgetCents ?: return@withTransaction null
        val after = spent(item.categoryId, month)
        val level = Budgets.level(after, limit)
        if (after > before && level != BudgetLevel.OK) BudgetAlert(category.id, category.name, level, after, limit) else null
    }

    /** Categorías que ya pasaron el 80 % de su límite en [month]. */
    suspend fun budgetAlerts(month: YearMonth): List<BudgetAlert> = db.withTransaction {
        dao.allCategories().filter { !it.archived && !it.isIncome }.mapNotNull { category ->
            val limit = category.budgetCents ?: return@mapNotNull null
            val spent = spent(category.id, month)
            Budgets.level(spent, limit).takeIf { it != BudgetLevel.OK }?.let { BudgetAlert(category.id, category.name, it, spent, limit) }
        }
    }

    private suspend fun spent(categoryId: Long, month: YearMonth) =
        dao.spent(categoryId, month.atDay(1).toString(), month.atEndOfMonth().toString())

    suspend fun deleteMovement(item: Movement) = dao.delete(item)

    /** Devuelve tal cual un movimiento borrado, con su mismo identificador. */
    suspend fun restoreMovement(item: Movement) { dao.insert(item) }

    suspend fun saveCategory(item: Category) {
        if (item.id == 0L) dao.insert(item) else dao.update(item)
    }

    /** Si la categoría ya se usó, se archiva para no perder el historial. Devuelve true si se archivó. */
    suspend fun removeCategory(item: Category): Boolean = db.withTransaction {
        if (dao.categoryUses(item.id) > 0) {
            dao.update(item.copy(archived = true, budgetCents = null))
            true
        } else {
            dao.delete(item)
            false
        }
    }

    suspend fun saveRecurring(item: Recurring, today: LocalDate = LocalDate.now()) {
        if (item.id == 0L) dao.insert(item) else dao.update(item)
        generateRecurring(today)
    }

    /** Los movimientos ya anotados se conservan. */
    suspend fun deleteRecurring(item: Recurring) = dao.delete(item)

    /** Al reactivar no se anotan los meses en que estuvo en pausa. */
    suspend fun setRecurringActive(item: Recurring, active: Boolean, today: LocalDate = LocalDate.now()) {
        val resumed = maxOf(YearMonth.parse(item.firstMonth), YearMonth.from(today)).toString()
        dao.update(item.copy(active = active, firstMonth = if (active) resumed else item.firstMonth))
        if (active) generateRecurring(today)
    }

    /**
     * Anota los ingresos y gastos fijos pendientes hasta hoy. Se puede llamar muchas veces sin duplicar nada.
     * Los de córdobas van primero: no esperan a internet.
     */
    suspend fun generateRecurring(today: LocalDate = LocalDate.now()): Int {
        val cordobas = generate(today, inUsd = false)
        dao.allRecurring().filter { it.active && it.inUsd }
            .flatMap { pending(it, today) }.distinctBy { YearMonth.from(it) }
            .forEach { officialRate(it) }
        return cordobas + generate(today, inUsd = true)
    }

    /** Gastos fijos activos que tocan ese día. */
    suspend fun expensesDue(date: LocalDate): List<Recurring> {
        val expenses = dao.allCategories().filter { !it.isIncome }.map { it.id }.toSet()
        return dao.allRecurring().filter {
            it.active && it.categoryId in expenses &&
                Recurrence.isDue(it.day, YearMonth.parse(it.firstMonth), it.lastMonth?.let(YearMonth::parse), date)
        }
    }

    private fun pending(item: Recurring, today: LocalDate) = Recurrence.pending(
        item.day, YearMonth.parse(item.firstMonth), item.lastMonth?.let(YearMonth::parse), today,
    )

    private suspend fun generate(today: LocalDate, inUsd: Boolean): Int = db.withTransaction {
        var created = 0
        val incomes = dao.allCategories().filter { it.isIncome }.map { it.id }.toSet()
        dao.allRecurring().filter { it.active && it.inUsd == inUsd }.forEach { item ->
            var last: LocalDate? = null
            for (date in pending(item, today)) {
                val rate = if (inUsd) savedRate(date)?.value else null
                // Sin tasa queda pendiente para la próxima vez.
                val cents = if (inUsd) rate?.let { Exchange.toCordobas(item.amountCents, it) } else item.amountCents
                if (cents == null) break
                val id = dao.insertGenerated(
                    Movement(
                        amountCents = cents, isIncome = item.categoryId in incomes, categoryId = item.categoryId,
                        date = date.toString(), note = item.name,
                        recurringId = item.id, recurringMonth = YearMonth.from(date).toString(),
                        usdCents = if (inUsd) item.amountCents else null, rate = rate,
                    ),
                )
                if (id != -1L) created++
                last = date
            }
            last?.let { dao.update(item.copy(lastMonth = YearMonth.from(it).toString())) }
        }
        created
    }

    suspend fun exportBackup(): String = db.withTransaction {
        BackupFormat.encode(
            Backup(
                BackupFormat.APP, BackupFormat.VERSION, BackupFormat.CURRENCY,
                dao.allCategories(), dao.allMovements(), dao.allRecurring(), dao.allSavings(),
                dao.allExchanges(), dao.allNotedDays(),
            ),
        )
    }

    /** Reemplaza todo en una sola operación: si algo falla, los datos anteriores siguen intactos. */
    suspend fun restore(backup: Backup) {
        db.withTransaction {
            dao.clearExchanges()
            dao.clearSavings()
            dao.clearMovements()
            dao.clearRecurring()
            dao.clearCategories()
            dao.insertCategories(backup.categories)
            dao.insertRecurring(backup.recurring)
            dao.insertMovements(backup.movements)
            dao.insertSavings(backup.savings)
            dao.insertExchanges(backup.exchanges)
            // Las copias anteriores a la racha no la traen: se conserva la del teléfono.
            backup.notedDays?.let {
                dao.clearNotedDays()
                dao.insertNoted(it)
            }
        }
    }
}
