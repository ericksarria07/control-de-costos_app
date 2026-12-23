package com.ericksv.gastos

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ericksv.gastos.data.BackupFormat
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.data.CurrencyExchange
import com.ericksv.gastos.data.GastosDatabase
import com.ericksv.gastos.data.Movement
import com.ericksv.gastos.data.NotEnoughSavingsException
import com.ericksv.gastos.data.Rate
import com.ericksv.gastos.data.Recurring
import com.ericksv.gastos.data.Repository
import com.ericksv.gastos.data.Saving
import com.ericksv.gastos.data.SavingsTotal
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
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private lateinit var db: GastosDatabase
    private lateinit var repo: Repository
    private var online = true
    private var requests = 0
    private val today = LocalDate.of(2026, 12, 19)
    private val later = LocalDate.of(2027, 1, 31)
    private val december = YearMonth.of(2026, 12)

    @Before fun open() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = GastosDatabase.inMemory(context)
        repo = Repository(db) { month ->
            requests++
            if (!online) throw IOException("sin conexión")
            (1..month.lengthOfMonth()).map { Rate(month.atDay(it).toString(), 366243) }
        }
    }

    @After fun close() = db.close()

    private suspend fun expenseCategory() = repo.categories.first().first { it.name == "Comida" }

    @Test fun movimientosSeSeparanPorMes() = runBlocking {
        val c = expenseCategory().id
        for (date in listOf("2026-11-30", "2026-12-01", "2026-12-31", "2027-01-01")) {
            repo.saveMovement(Movement(amountCents = 100, isIncome = false, categoryId = c, date = date), later)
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
        repo.saveRecurring(Recurring(name = "Renta", amountCents = 500, categoryId = c, day = 31, firstMonth = "2026-10"), today)
        repo.saveMovement(Movement(amountCents = 1999, isIncome = false, categoryId = c, date = "2026-12-05", note = "ñ €"))
        repo.saveRecurring(Recurring(name = "Streaming", amountCents = 1000, categoryId = c, day = 2, firstMonth = "2026-12", inUsd = true), today)
        repo.saveSaving(Saving(amountCents = 73249, date = "2026-12-19", usdCents = 2000, rate = 366243))
        repo.saveExchange(CurrencyExchange(date = "2026-12-19", usdCents = 10000, cordobaCents = 365000, toCordobas = true))
        val copy = repo.exportBackup()
        repo.deleteExchange(repo.exchanges(december).first().single())
        repo.deleteSaving(repo.savings(december).first().single())
        repo.movements(december).first().forEach { repo.deleteMovement(it) }
        repo.restore(BackupFormat.decode(copy))
        assertEquals(copy, repo.exportBackup())
    }

    @Test fun sobranteDeLosUltimosMeses() = runBlocking {
        val c = expenseCategory().id
        val salary = repo.categories.first().first { it.name == "Sueldo" }.id
        repo.saveMovement(Movement(amountCents = 1000, isIncome = true, categoryId = salary, date = "2026-12-01"))
        repo.saveMovement(Movement(amountCents = 300, isIncome = false, categoryId = c, date = "2026-12-31"), later)
        repo.saveMovement(Movement(amountCents = 200, isIncome = false, categoryId = c, date = "2026-10-15"))
        repo.saveMovement(Movement(amountCents = 999, isIncome = false, categoryId = c, date = "2026-09-30"))
        repo.saveSaving(Saving(amountCents = 500, date = "2026-12-19"))
        val nets = repo.monthNets(december, 3).first().map { it.month to it.net }
        assertEquals(listOf("2026-10" to -200L, "2026-11" to 0L, "2026-12" to 700L), nets)
    }

    @Test fun losRetirosNoDejanElAhorroEnNegativo() = runBlocking {
        suspend fun fails(block: suspend () -> Unit) = try {
            block()
            false
        } catch (_: NotEnoughSavingsException) {
            true
        }
        repo.saveSaving(Saving(amountCents = 50000, date = "2026-11-10"))
        repo.saveSaving(Saving(amountCents = 73249, date = "2026-12-01", usdCents = 2000, rate = 366243))
        // Otra tasa al retirar: los dólares cuadran igual, sin dejar restos en córdobas.
        repo.saveSaving(Saving(amountCents = 73000, date = "2026-12-05", usdCents = 2000, rate = 365000, isWithdrawal = true))
        repo.saveSaving(Saving(amountCents = 20000, date = "2026-12-06", isWithdrawal = true))
        assertEquals(SavingsTotal(30000, 0), repo.savingsTotal.first())

        assertTrue(fails { repo.saveSaving(Saving(amountCents = 30001, date = "2026-12-07", isWithdrawal = true)) })
        assertTrue(fails { repo.saveSaving(Saving(amountCents = 366, date = "2026-12-07", usdCents = 10, rate = 366243, isWithdrawal = true)) })
        assertTrue(fails { repo.deleteSaving(repo.savings(YearMonth.of(2026, 11)).first().single()) })
        assertEquals(SavingsTotal(30000, 0), repo.savingsTotal.first())
        assertFalse(fails { repo.saveSaving(Saving(amountCents = 30000, date = "2026-12-07", isWithdrawal = true)) })
        assertEquals(SavingsTotal(0, 0), repo.savingsTotal.first())
    }

    @Test fun laTasaSeConsultaUnaVezPorMesYSirveSinConexion() = runBlocking {
        assertEquals("2026-12-19", repo.officialRate(today)?.date)
        repo.officialRate(LocalDate.of(2026, 12, 3))
        assertEquals(1, requests)
        online = false
        assertEquals("2026-12-31", repo.officialRate(LocalDate.of(2027, 1, 5))?.date)
        assertEquals("2026-12-01", repo.officialRate(LocalDate.of(2026, 11, 5))?.date)
    }

    @Test fun gastoFijoEnDolaresEsperaLaTasa() = runBlocking {
        val c = expenseCategory().id
        online = false
        repo.saveRecurring(Recurring(name = "Renta", amountCents = 2000, categoryId = c, day = 1, firstMonth = "2026-12", inUsd = true), today)
        repo.saveRecurring(Recurring(name = "Agua", amountCents = 500, categoryId = c, day = 1, firstMonth = "2026-12"), today)
        assertEquals(listOf("Agua"), repo.movements(december).first().map { it.note })
        online = true
        assertEquals(1, repo.generateRecurring(today))
        assertEquals(0, repo.generateRecurring(today))
        val rent = repo.movements(december).first().single { it.note == "Renta" }
        assertEquals(listOf(73249L, 2000L, 366243L), listOf(rent.amountCents, rent.usdCents, rent.rate))
    }

    @Test fun soloCuentaLoAnotadoElMismoDia() = runBlocking {
        val c = expenseCategory().id
        fun item(date: String) = Movement(amountCents = 100, isIncome = false, categoryId = c, date = date)
        repo.saveMovement(item("2026-12-18"), today)
        repo.saveRecurring(Recurring(name = "Renta", amountCents = 500, categoryId = c, day = 19, firstMonth = "2026-12"), today)
        repo.saveMovement(repo.movements(december).first().first { it.date == "2026-12-18" }.copy(date = "2026-12-19"), today)
        assertEquals(emptyList<String>(), repo.notedDays.first())
        assertFalse(repo.isNoted(today))

        repo.saveMovement(item("2026-12-19"), today)
        assertEquals(listOf("2026-12-19"), repo.notedDays.first())
        repo.movements(december).first().forEach { repo.deleteMovement(it) }
        assertTrue(repo.isNoted(today))
        val tomorrow = today.plusDays(1)
        repo.saveExchange(CurrencyExchange(date = "2026-12-20", usdCents = 100, cordobaCents = 3650, toCordobas = true), tomorrow)
        assertTrue(repo.isNoted(tomorrow))
    }

    @Test fun hoyNoGasteSeDeshaceSoloSiNoSeAnotoNada() = runBlocking {
        val c = expenseCategory().id
        repo.noteNothing(today)
        assertTrue(repo.isNoted(today))
        repo.undoNothing(today)
        assertFalse(repo.isNoted(today))
        repo.noteNothing(today)
        repo.saveMovement(Movement(amountCents = 100, isIncome = false, categoryId = c, date = "2026-12-19"), today)
        repo.noteNothing(today)
        repo.undoNothing(today)
        assertTrue(repo.isNoted(today))
    }

    @Test fun restaurarUnaCopiaViejaConservaLaRacha() = runBlocking {
        repo.noteNothing(today)
        val copy = BackupFormat.decode(repo.exportBackup())
        repo.noteNothing(today.plusDays(1))
        repo.restore(copy.copy(notedDays = null))
        assertEquals(2, repo.notedDays.first().size)
        repo.restore(copy)
        assertEquals(listOf("2026-12-19"), repo.notedDays.first())
    }

    @Test fun elIngresoFijoSeAnotaComoIngresoSinAdelantarse() = runBlocking {
        val salary = repo.categories.first().first { it.name == "Sueldo" }.id
        repo.saveRecurring(Recurring(name = "Quincena", amountCents = 900, categoryId = salary, day = 15, firstMonth = "2026-12"), today)
        repo.saveRecurring(Recurring(name = "Fin de mes", amountCents = 700, categoryId = salary, day = 31, firstMonth = "2026-12"), today)
        val first = repo.movements(december).first().single()
        assertEquals(Triple("Quincena", true, "2026-12-15"), Triple(first.note, first.isIncome, first.date))
        assertEquals(1, repo.generateRecurring(LocalDate.of(2026, 12, 31)))
        assertEquals(1600L, repo.monthNets(december, 1).first().single().net)
    }

    @Test fun noSeGuardaNadaConFechaFutura() = runBlocking {
        suspend fun fails(block: suspend () -> Unit) = try {
            block()
            false
        } catch (_: IllegalArgumentException) {
            true
        }
        val c = expenseCategory().id
        assertTrue(fails { repo.saveMovement(Movement(amountCents = 100, isIncome = false, categoryId = c, date = "2026-12-20"), today) })
        assertTrue(fails { repo.saveSaving(Saving(amountCents = 100, date = "2026-12-20"), today) })
        assertTrue(fails { repo.saveExchange(CurrencyExchange(date = "2026-12-20", usdCents = 100, cordobaCents = 3650, toCordobas = true), today) })
        assertTrue(repo.movements(december).first().isEmpty())
        assertFalse(fails { repo.saveMovement(Movement(amountCents = 100, isIncome = false, categoryId = c, date = "2026-12-19"), today) })
    }

    @Test fun avisosDeGastosFijosYLimites() = runBlocking {
        val food = expenseCategory().copy(budgetCents = 1000)
        repo.saveCategory(food)
        val salary = repo.categories.first().first { it.name == "Sueldo" }.id
        repo.saveRecurring(Recurring(name = "Internet", amountCents = 900, categoryId = food.id, day = 20, firstMonth = "2026-12"), today)
        repo.saveRecurring(Recurring(name = "Pago", amountCents = 900, categoryId = salary, day = 20, firstMonth = "2026-12"), today)
        val tomorrow = today.plusDays(1)
        assertEquals(listOf("Internet"), repo.expensesDue(tomorrow).map { it.name })
        assertTrue(repo.expensesDue(today).isEmpty())
        assertTrue(repo.budgetAlerts(december).isEmpty())
        repo.generateRecurring(tomorrow)
        assertTrue(repo.expensesDue(tomorrow).isEmpty())
        assertEquals(listOf(BudgetLevel.NEAR), repo.budgetAlerts(december).map { it.level })
    }
}
