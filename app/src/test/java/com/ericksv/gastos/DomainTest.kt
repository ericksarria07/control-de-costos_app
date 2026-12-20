package com.ericksv.gastos

import com.ericksv.gastos.data.Backup
import com.ericksv.gastos.data.BackupFormat
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.data.InvalidBackupException
import com.ericksv.gastos.data.Movement
import com.ericksv.gastos.domain.BudgetLevel
import com.ericksv.gastos.domain.Budgets
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.Recurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class DomainTest {
    @Test fun `interpreta montos con punto, coma y miles`() {
        mapOf(
            "12" to 1200L, "12.5" to 1250L, "12,50" to 1250L, "0.1" to 10L, ".5" to 50L, "19.99" to 1999L,
            "1,234" to 123400L, "1.234" to 123400L, "1,234.56" to 123456L, "1.234,56" to 123456L,
            "1,234,567" to 123456700L, "12." to 1200L,
        ).forEach { (text, cents) -> assertEquals(text, cents, Money.parse(text)) }
    }

    @Test fun `rechaza montos invalidos`() {
        listOf("", ".", "abc", "-5", "1.2345", "12,34,56", "1.2.3", "1,23,456.00", "9999999999").forEach {
            assertNull(it, Money.parse(it))
        }
    }

    @Test fun `el texto de edicion vuelve al mismo monto`() {
        for (locale in listOf(Locale.US, Locale.forLanguageTag("es-ES"), Locale.forLanguageTag("es-MX"))) {
            for (cents in listOf(1L, 10L, 99L, 100L, 123456L, 100000L, Money.MAX_CENTS)) {
                assertEquals(cents, Money.parse(Money.toInput(cents, locale)))
            }
        }
    }

    @Test fun `niveles de presupuesto`() {
        assertEquals(BudgetLevel.OK, Budgets.level(7999, 10000))
        assertEquals(BudgetLevel.NEAR, Budgets.level(8000, 10000))
        assertEquals(BudgetLevel.NEAR, Budgets.level(9999, 10000))
        assertEquals(BudgetLevel.OVER, Budgets.level(10000, 10000))
    }

    @Test fun `el dia 31 se ajusta a meses cortos`() {
        val dates = Recurrence.pending(31, YearMonth.of(2028, 1), null, LocalDate.of(2028, 4, 30))
        assertEquals(listOf("2028-01-31", "2028-02-29", "2028-03-31", "2028-04-30"), dates.map { it.toString() })
        assertEquals("2027-02-28", Recurrence.dateIn(YearMonth.of(2027, 2), 29).toString())
    }

    @Test fun `solo anota lo pendiente y nunca el futuro`() {
        val first = YearMonth.of(2026, 11)
        assertEquals(1, Recurrence.pending(20, first, null, LocalDate.of(2026, 12, 19)).size)
        assertEquals(2, Recurrence.pending(20, first, null, LocalDate.of(2026, 12, 20)).size)
        assertEquals(0, Recurrence.pending(20, first, YearMonth.of(2026, 12), LocalDate.of(2026, 12, 31)).size)
        assertEquals(1, Recurrence.pending(1, first, YearMonth.of(2026, 12), LocalDate.of(2027, 1, 1)).size)
    }

    private val good = Backup(
        BackupFormat.APP, BackupFormat.VERSION, "MXN",
        listOf(Category(1, "Comida", false, 5000), Category(2, "Sueldo", true)),
        listOf(Movement(1, 100, false, 1, "2026-12-19", "pan")), emptyList(),
    )

    @Test fun `la copia conserva los datos`() = assertEquals(good, BackupFormat.decode(BackupFormat.encode(good)))

    @Test fun `rechaza copias danadas`() {
        val bad = listOf(
            "hola", "{}",
            BackupFormat.encode(good.copy(app = "otra")),
            BackupFormat.encode(good.copy(version = 99)),
            BackupFormat.encode(good.copy(currency = "???")),
            BackupFormat.encode(good.copy(categories = emptyList())),
            BackupFormat.encode(good.copy(movements = listOf(good.movements[0].copy(categoryId = 9)))),
            BackupFormat.encode(good.copy(movements = listOf(good.movements[0].copy(amountCents = -1)))),
            BackupFormat.encode(good.copy(movements = listOf(good.movements[0].copy(date = "2026-13-01")))),
            BackupFormat.encode(good.copy(movements = good.movements + good.movements)),
        )
        bad.forEach { assertThrows(it, InvalidBackupException::class.java) { BackupFormat.decode(it) } }
    }
}
