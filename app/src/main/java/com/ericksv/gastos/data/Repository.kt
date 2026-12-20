package com.ericksv.gastos.data

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.room.withTransaction
import com.ericksv.gastos.domain.BudgetLevel
import com.ericksv.gastos.domain.Budgets
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.Recurrence
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.YearMonth

/** Aviso que se muestra al guardar un gasto que cruza el 80 % o el 100 % del presupuesto. */
data class BudgetAlert(val category: String, val level: BudgetLevel, val spentCents: Long, val limitCents: Long)

class Repository(private val db: GastosDatabase, private val prefs: SharedPreferences) {
    private val dao = db.dao()

    val categories: Flow<List<Category>> = dao.categories()
    val recurring: Flow<List<Recurring>> = dao.recurring()

    private val _currency = MutableStateFlow(prefs.getString("currency", null) ?: Money.defaultCurrency())
    val currency: StateFlow<String> = _currency

    fun setCurrency(code: String) {
        prefs.edit { putString("currency", code) }
        _currency.value = code
    }

    fun movements(month: YearMonth): Flow<List<Movement>> =
        dao.movements(month.atDay(1).toString(), month.atEndOfMonth().toString())

    suspend fun movement(id: Long): Movement? = dao.movement(id)

    suspend fun saveMovement(item: Movement): BudgetAlert? = db.withTransaction {
        require(item.amountCents in 1..Money.MAX_CENTS)
        val month = YearMonth.from(LocalDate.parse(item.date))
        val before = spent(item.categoryId, month)
        if (item.id == 0L) dao.insert(item) else dao.update(item)
        if (item.isIncome) return@withTransaction null

        val category = dao.category(item.categoryId) ?: return@withTransaction null
        val limit = category.budgetCents ?: return@withTransaction null
        val after = spent(item.categoryId, month)
        val level = Budgets.level(after, limit)
        if (after > before && level != BudgetLevel.OK) BudgetAlert(category.name, level, after, limit) else null
    }

    private suspend fun spent(categoryId: Long, month: YearMonth) =
        dao.spent(categoryId, month.atDay(1).toString(), month.atEndOfMonth().toString())

    suspend fun deleteMovement(item: Movement) = dao.delete(item)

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

    /** Anota los pagos pendientes hasta hoy. Se puede llamar muchas veces sin duplicar nada. */
    suspend fun generateRecurring(today: LocalDate = LocalDate.now()): Int = db.withTransaction {
        var created = 0
        dao.allRecurring().filter { it.active }.forEach { item ->
            val dates = Recurrence.pending(
                item.day, YearMonth.parse(item.firstMonth), item.lastMonth?.let(YearMonth::parse), today,
            )
            dates.forEach { date ->
                val id = dao.insertGenerated(
                    Movement(
                        amountCents = item.amountCents, isIncome = false, categoryId = item.categoryId,
                        date = date.toString(), note = item.name,
                        recurringId = item.id, recurringMonth = YearMonth.from(date).toString(),
                    ),
                )
                if (id != -1L) created++
            }
            dates.lastOrNull()?.let { dao.update(item.copy(lastMonth = YearMonth.from(it).toString())) }
        }
        created
    }

    suspend fun exportBackup(): String = db.withTransaction {
        BackupFormat.encode(
            Backup(
                BackupFormat.APP, BackupFormat.VERSION, currency.value,
                dao.allCategories(), dao.allMovements(), dao.allRecurring(),
            ),
        )
    }

    /** Reemplaza todo en una sola operación: si algo falla, los datos anteriores siguen intactos. */
    suspend fun restore(backup: Backup) {
        db.withTransaction {
            dao.clearMovements()
            dao.clearRecurring()
            dao.clearCategories()
            dao.insertCategories(backup.categories)
            dao.insertRecurring(backup.recurring)
            dao.insertMovements(backup.movements)
        }
        setCurrency(backup.currency)
    }
}
