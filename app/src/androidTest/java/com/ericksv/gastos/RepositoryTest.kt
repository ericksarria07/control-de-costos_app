package com.ericksv.gastos

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ericksv.gastos.data.BackupFormat
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.data.GastosDatabase
import com.ericksv.gastos.data.Movement
import com.ericksv.gastos.data.Recurring
import com.ericksv.gastos.data.Repository
import com.ericksv.gastos.domain.BudgetLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private lateinit var db: GastosDatabase
    private lateinit var repo: Repository
    private val today = LocalDate.of(2026, 12, 19)
    private val december = YearMonth.of(2026, 12)

    @Before fun open() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = GastosDatabase.inMemory(context)
        repo = Repository(db, context.getSharedPreferences("prueba", Context.MODE_PRIVATE))
    }

    @After fun close() = db.close()

    private suspend fun expenseCategory() = repo.categories.first().first { it.name == "Comida" }

    @Test fun movimientosSeSeparanPorMes() = runBlocking {
        val c = expenseCategory().id
        for (date in listOf("2026-11-30", "2026-12-01", "2026-12-31", "2027-01-01")) {
            repo.saveMovement(Movement(amountCents = 100, isIncome = false, categoryId = c, date = date))
        }
        assertEquals(listOf("2026-12-31", "2026-12-01"), repo.movements(december).first().map { it.date })
    }

    @Test fun avisaAlOchentaYAlCien() = runBlocking {
        val c = expenseCategory().copy(budgetCents = 10000)
        repo.saveCategory(c)
        fun item(cents: Long) = Movement(amountCents = cents, isIncome = false, categoryId = c.id, date = "2026-12-10")
        assertNull(repo.saveMovement(item(7999)))
        assertEquals(BudgetLevel.NEAR, repo.saveMovement(item(1))?.level)
        assertEquals(BudgetLevel.OVER, repo.saveMovement(item(2000))?.level)
    }

    @Test fun gastoFijoNoSeDuplicaNiRevive() = runBlocking {
        val c = expenseCategory().id
        repo.saveRecurring(Recurring(name = "Renta", amountCents = 500, categoryId = c, day = 1, firstMonth = "2026-11"), today)
        assertEquals(0, repo.generateRecurring(today))
        val created = repo.movements(december).first().single()
        repo.deleteMovement(created)
        assertEquals(0, repo.generateRecurring(today))
        assertTrue(repo.movements(december).first().isEmpty())
        assertEquals(1, repo.generateRecurring(LocalDate.of(2027, 1, 1)))
    }

    @Test fun laPausaNoAnotaMesesAtrasados() = runBlocking {
        val c = expenseCategory().id
        repo.saveRecurring(Recurring(name = "Gym", amountCents = 500, categoryId = c, day = 1, firstMonth = "2026-12"), today)
        repo.setRecurringActive(repo.recurring.first().single(), false, today)
        assertEquals(0, repo.generateRecurring(LocalDate.of(2027, 3, 15)))
        repo.setRecurringActive(repo.recurring.first().single(), true, LocalDate.of(2027, 3, 15))
        assertTrue(repo.movements(YearMonth.of(2027, 2)).first().isEmpty())
        assertEquals(1, repo.movements(YearMonth.of(2027, 3)).first().size)
    }

    @Test fun categoriaUsadaSeArchiva() = runBlocking {
        val c = expenseCategory()
        repo.saveMovement(Movement(amountCents = 100, isIncome = false, categoryId = c.id, date = "2026-12-01"))
        assertTrue(repo.removeCategory(c))
        assertEquals(1, repo.movements(december).first().size)
        repo.saveCategory(Category(name = "Temporal", isIncome = false))
        assertFalse(repo.removeCategory(repo.categories.first().first { it.name == "Temporal" }))
    }

    @Test fun exportarYRestaurarDejaTodoIgual() = runBlocking {
        val c = expenseCategory().id
        repo.setCurrency("MXN")
        repo.saveRecurring(Recurring(name = "Renta", amountCents = 500, categoryId = c, day = 31, firstMonth = "2026-10"), today)
        repo.saveMovement(Movement(amountCents = 1999, isIncome = false, categoryId = c, date = "2026-12-05", note = "ñ €"))
        val copy = repo.exportBackup()
        repo.movements(december).first().forEach { repo.deleteMovement(it) }
        repo.setCurrency("USD")
        repo.restore(BackupFormat.decode(copy))
        assertEquals(copy, repo.exportBackup())
        assertEquals("MXN", repo.currency.value)
    }
}
