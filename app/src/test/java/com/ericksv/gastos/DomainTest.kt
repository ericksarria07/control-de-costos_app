package com.ericksv.gastos

import com.ericksv.gastos.domain.StoryEntry
import com.ericksv.gastos.data.NotedDay
import com.ericksv.gastos.domain.DayHeat
import com.ericksv.gastos.domain.BudgetNotices
import com.ericksv.gastos.domain.EntryDate
import com.ericksv.gastos.domain.MonthStory
import com.ericksv.gastos.domain.Streak
import com.ericksv.gastos.domain.Liquid
import com.ericksv.gastos.domain.CategoryIcons
import com.ericksv.gastos.domain.Welcome
import java.time.LocalDateTime
import java.time.LocalTime
import com.ericksv.gastos.domain.AppLock
import com.ericksv.gastos.domain.Reminder
import com.ericksv.gastos.domain.Spending
import com.ericksv.gastos.domain.CategoryMonth
import com.ericksv.gastos.domain.CopyReminder
import com.ericksv.gastos.data.Backup
import com.ericksv.gastos.data.BackupFormat
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.data.CurrencyExchange
import com.ericksv.gastos.data.InvalidBackupException
import com.ericksv.gastos.data.Movement
import com.ericksv.gastos.data.Saving
import com.ericksv.gastos.domain.BudgetLevel
import com.ericksv.gastos.domain.Budgets
import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.Recurrence
import com.ericksv.gastos.domain.SavingsShare
import com.ericksv.gastos.domain.Search
import com.ericksv.gastos.ui.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import com.ericksv.gastos.data.Recurring
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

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
        for (cents in listOf(1L, 10L, 99L, 100L, 123456L, 100000L, Money.MAX_CENTS)) {
            assertEquals(cents, Money.parse(Money.toInput(cents)))
        }
        for (rate in listOf(1L, 366243L, 365000L, 360000L, Exchange.MAX_RATE)) {
            assertEquals(rate, Exchange.parse(Exchange.toInput(rate)))
        }
    }

    @Test fun `formato de cordobas y dolares`() {
        assertEquals("C$1,234.50", Money.format(123450))
        assertEquals("US$20", Money.format(2000, usd = true))
        assertEquals("−C$0.05", Money.format(-5))
        assertEquals("C$36.6243", Exchange.format(366243))
        assertEquals("C$36.50", Exchange.format(365000))
    }

    @Test fun `convierte dolares redondeando al centavo`() {
        assertEquals(73249L, Exchange.toCordobas(2000, 366243))
        assertEquals(73000L, Exchange.toCordobas(2000, 365000))
        assertEquals(37L, Exchange.toCordobas(1, 366243))
        assertNull(Exchange.toCordobas(Money.MAX_CENTS, 366243))
        assertNull(Exchange.toCordobas(1, 1))
    }

    @Test fun `tasa y montos de un cambio`() {
        assertEquals(365000L, Exchange.effectiveRate(10000, 365000))
        assertEquals(366243L, Exchange.effectiveRate(10000, 366243))
        assertEquals(10000L, Exchange.toDollars(366243, 366243))
        assertEquals(2730L, Exchange.toDollars(100000, 366243))
        listOf(0L to 100L, 100L to 0L, -1L to 100L, 1L to Money.MAX_CENTS).forEach { (usd, cordobas) ->
            assertNull(Exchange.effectiveRate(usd, cordobas))
        }
        assertNull(Exchange.toDollars(1, 366243))
    }

    @Test fun `un cambio mueve dinero entre monedas sin tocar el saldo`() {
        val income = Movement(1, 366243, true, 2, "2026-12-01", usdCents = 10000, rate = 366243)
        val spent = Movement(2, 50000, false, 1, "2026-12-02")
        val before = UiState(movements = listOf(income, spent))
        assertEquals(listOf(-50000L, 10000L), listOf(before.cordobaBalance, before.dollarBalance))

        val sold = before.copy(exchanges = listOf(CurrencyExchange(1, "2026-12-03", 10000, 365000, true)))
        assertEquals(listOf(315000L, 0L), listOf(sold.cordobaBalance, sold.dollarBalance))
        val bought = before.copy(exchanges = listOf(CurrencyExchange(1, "2026-12-03", 1000, 37000, false)))
        assertEquals(listOf(-87000L, 11000L), listOf(bought.cordobaBalance, bought.dollarBalance))
        for (state in listOf(sold, bought)) {
            assertEquals(listOf(before.balance, before.income, before.spent), listOf(state.balance, state.income, state.spent))
        }
    }

    @Test fun `busca sin tildes, por palabras y por monto`() {
        val text = Search.normalize("Comida Café con leche en la Ñoquería")
        val amounts = listOf(45050L, 123400L)
        listOf("cafe", "CAFÉ", "comida leche", "ñoq", "noq", "450", "450.5", "450.50", "450,50", "1234", "1,234", "c$450", "cafe 450", " ")
            .forEach { assertTrue(it, Search.matches(it, text, amounts)) }
        listOf("taxi", "cafe taxi", "45", "451", "450.6", "cafe 99", "$").forEach { assertFalse(it, Search.matches(it, text, amounts)) }
        assertTrue(Search.matches("us$20", "", listOf(73249L, 2000L)))
    }

    @Test fun `valida la tasa escrita`() {
        assertEquals(366243L, Exchange.parse("36.6243"))
        assertEquals(366200L, Exchange.parse(" 36,62 "))
        listOf("", "0", "0.0000", "abc", "-36", "36.", "36.62431", "1,036.5", "1001").forEach { assertNull(it, Exchange.parse(it)) }
    }

    @Test fun `lee la respuesta del Banco Central`() {
        fun day(date: String, value: String) = "<Tc><Fecha>$date</Fecha><Valor>$value</Valor><Ano>2026</Ano></Tc>"
        val month = YearMonth.of(2026, 12)
        assertEquals(
            mapOf("2026-12-01" to 366243L, "2026-12-31" to 366250L),
            Exchange.parseMonth(day("2026-12-01", "36.6243") + day("2026-12-31", "36.6250"), month),
        )
        val bad = day("2026-11-30", "36.6") + day("2026-12-32", "36.6") + day("2026-12-02", "0") + day("2026-12-03", "x")
        listOf("", "<html>Error</html>", bad).forEach { assertEquals(emptyMap<String, Long>(), Exchange.parseMonth(it, month)) }
    }

    @Test fun `reparte los ingresos entre guardado y sobrante`() {
        assertEquals(SavingsShare(0.25f, 0.25f, 50, 2500), SavingsShare.of(10000, 5000, 2500))
        assertEquals(SavingsShare(0.5f, 0f, 50, 0), SavingsShare.of(10000, 5000, 9000))
        assertEquals(SavingsShare(0f, 0f, 0, 0), SavingsShare.of(5000, 8000, 1000))
        assertEquals(SavingsShare(0f, 0f, 0, 0), SavingsShare.of(0, 0, 0))
        assertEquals(SavingsShare(0f, 0.5f, 50, 5000), SavingsShare.of(10000, 5000, -3000))
    }

    @Test fun `montos cortos`() {
        mapOf(0L to "0", 95000L to "950", 99999L to "1k", 1250000L to "12.5k", -325369L to "−3.3k", 120000000L to "1.2M", -10L to "0")
            .forEach { (cents, text) -> assertEquals(text, Money.compact(cents)) }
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
        BackupFormat.APP, BackupFormat.VERSION, "NIO",
        listOf(Category(1, "Comida", false, 5000), Category(2, "Sueldo", true)),
        listOf(
            Movement(1, 100, false, 1, "2026-12-19", "pan"),
            Movement(2, 73249, false, 1, "2026-12-19", usdCents = 2000, rate = 366243),
        ), emptyList(),
        listOf(Saving(1, 73249, "2026-12-19", "banco", usdCents = 2000, rate = 366243), Saving(2, 36624, "2026-12-19", usdCents = 1000, rate = 366243, isWithdrawal = true)),
        listOf(CurrencyExchange(1, "2026-12-19", 10000, 365000, true, "banco")),
    )

    @Test fun `la copia conserva los datos`() = assertEquals(good, BackupFormat.decode(BackupFormat.encode(good)))

    @Test fun `lee copias de la version 1 como cordobas`() {
        val old = """{"app":"com.ericksv.gastos","version":1,"currency":"USD","categories":[
            {"id":1,"name":"Comida","isIncome":false,"budgetCents":5000,"archived":false},
            {"id":2,"name":"Sueldo","isIncome":true,"budgetCents":null,"archived":false}],
            "movements":[{"id":1,"amountCents":100,"isIncome":false,"categoryId":1,"date":"2026-12-19",
            "note":"pan","recurringId":null,"recurringMonth":null}],"recurring":[]}"""
        assertEquals(good.copy(movements = good.movements.take(1), savings = emptyList(), exchanges = emptyList()), BackupFormat.decode(old))
    }

    @Test fun `rechaza copias danadas`() {
        val bad = listOf(
            "hola", "{}",
            BackupFormat.encode(good.copy(app = "otra")),
            BackupFormat.encode(good.copy(version = 99)),
            BackupFormat.encode(good.copy(currency = "USD")),
            BackupFormat.encode(good.copy(movements = listOf(good.movements[1].copy(rate = null)))),
            BackupFormat.encode(good.copy(movements = listOf(good.movements[1].copy(amountCents = 1)))),
            BackupFormat.encode(good.copy(categories = emptyList())),
            BackupFormat.encode(good.copy(movements = listOf(good.movements[0].copy(categoryId = 9)))),
            BackupFormat.encode(good.copy(movements = listOf(good.movements[0].copy(amountCents = -1)))),
            BackupFormat.encode(good.copy(movements = listOf(good.movements[0].copy(date = "2026-13-01")))),
            BackupFormat.encode(good.copy(movements = good.movements + good.movements)),
            BackupFormat.encode(good.copy(savings = good.savings + good.savings)),
            BackupFormat.encode(good.copy(exchanges = good.exchanges + good.exchanges)),
            BackupFormat.encode(good.copy(exchanges = listOf(good.exchanges[0].copy(usdCents = 0)))),
            BackupFormat.encode(good.copy(exchanges = listOf(good.exchanges[0].copy(date = "ayer")))),
            BackupFormat.encode(good.copy(savings = good.savings.drop(1))),
            BackupFormat.encode(good.copy(savings = listOf(Saving(1, 5, "2026-12-19", isWithdrawal = true)))),
            BackupFormat.encode(good.copy(savings = listOf(good.savings[0].copy(amountCents = 1)))),
        )
        bad.forEach { assertThrows(it, InvalidBackupException::class.java) { BackupFormat.decode(it) } }
    }

    @Test fun `avisa si la copia automatica lleva 14 dias sin hacerse`() {
        val start = LocalDate.of(2026, 12, 20)
        assertFalse(CopyReminder.isDue(null, start, start.plusDays(13)))
        assertTrue(CopyReminder.isDue(null, start, start.plusDays(14)))
        assertFalse(CopyReminder.isDue(start.plusDays(10), start, start.plusDays(23)))
        assertTrue(CopyReminder.isDue(start.plusDays(10), start, start.plusDays(24)))
        // Si se atrasa el reloj, no avisa.
        assertFalse(CopyReminder.isDue(start.plusDays(10), start, start))
    }

    @Test fun `gasto por mes con meses vacios en cero`() {
        val rows = listOf(CategoryMonth("2026-12", 1, 500), CategoryMonth("2026-12", 2, 250), CategoryMonth("2026-10", 1, 100))
        assertEquals(listOf(0L, 100L, 0L, 750L), Spending.months(rows, YearMonth.of(2026, 12), 4).map { it.cents })
        assertEquals(YearMonth.of(2026, 9), Spending.months(emptyList(), YearMonth.of(2026, 12), 4).first().month)
        assertEquals(mapOf(1L to 600L, 2L to 250L), Spending.byCategory(rows))
    }

    @Test fun `compara hasta el mismo dia si el mes sigue en curso`() {
        assertEquals(20, Spending.comparedUntil(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 20)))
        assertEquals(28, Spending.comparedUntil(YearMonth.of(2027, 3), LocalDate.of(2027, 3, 31)))
        assertEquals(30, Spending.comparedUntil(YearMonth.of(2026, 12), LocalDate.of(2027, 1, 5)))
    }

    @Test fun `el recordatorio toca hoy si la hora no paso y si no manana`() {
        val eight = LocalTime.of(20, 0)
        assertEquals(LocalDateTime.of(2026, 12, 20, 20, 0), Reminder.nextRun(LocalDateTime.of(2026, 12, 20, 9, 30), eight))
        assertEquals(LocalDateTime.of(2026, 12, 21, 20, 0), Reminder.nextRun(LocalDateTime.of(2026, 12, 20, 20, 0), eight))
        assertEquals(LocalDateTime.of(2027, 1, 1, 20, 0), Reminder.nextRun(LocalDateTime.of(2026, 12, 31, 23, 59), eight))
        assertEquals("8:00 p. m.", Reminder.label(eight))
        assertEquals("12:05 a. m.", Reminder.label(LocalTime.of(0, 5)))
        assertEquals("12:00 p. m.", Reminder.label(LocalTime.NOON))
    }

    @Test fun `la huella se pide al abrir y tras dos minutos fuera`() {
        assertFalse(AppLock.shouldLock(enabled = false, firstOpen = true, awayMs = 0))
        assertTrue(AppLock.shouldLock(enabled = true, firstOpen = true, awayMs = 0))
        assertFalse(AppLock.shouldLock(enabled = true, firstOpen = false, awayMs = 119_000))
        assertTrue(AppLock.shouldLock(enabled = true, firstOpen = false, awayMs = 120_000))
    }

    @Test fun `la bienvenida sale sin sesion o si falta decidir que hacer con las copias`() {
        assertTrue(Welcome.shouldShow(signedIn = false, mustChoose = false, skipped = false))
        assertFalse(Welcome.shouldShow(signedIn = false, mustChoose = false, skipped = true))
        assertFalse(Welcome.shouldShow(signedIn = true, mustChoose = false, skipped = false))
        assertTrue(Welcome.shouldShow(signedIn = true, mustChoose = true, skipped = false))
        assertFalse(Welcome.shouldShow(signedIn = true, mustChoose = true, skipped = true))
    }

    @Test fun `adivina el icono por el nombre de la categoria`() {
        assertEquals("comida", CategoryIcons.guess("Comida", false))
        assertEquals("cafe", CategoryIcons.guess("Café de la mañana", false))
        assertEquals("transporte", CategoryIcons.guess("TAXI y bus", false))
        assertEquals("servicios", CategoryIcons.guess("Luz y agua", false))
        assertEquals("telefono", CategoryIcons.guess("Recarga celular", false))
        assertEquals("sueldo", CategoryIcons.guess("Sueldo", true))
        assertEquals("ingresos", CategoryIcons.guess("Otros ingresos", true))
        assertEquals("otros", CategoryIcons.guess("Varios", false))
        assertEquals("ingresos", CategoryIcons.guess("Varios", true))
        // El elegido gana, salvo que no exista.
        assertEquals("regalo", CategoryIcons.of("Comida", "regalo", false))
        assertEquals("comida", CategoryIcons.of("Comida", "inventado", false))
    }

    @Test fun `la copia conserva el icono y lee las viejas sin el`() {
        val withIcon = good.copy(categories = good.categories.map { it.copy(icon = "regalo") })
        assertEquals(withIcon, BackupFormat.decode(BackupFormat.encode(withIcon)))
        val old = BackupFormat.encode(good).replace(Regex(""",\s*"icon"\s*:\s*"""""), "")
        assertTrue("icon" !in old)
        assertEquals(good, BackupFormat.decode(old))
    }

    @Test fun `el nivel del agua es la parte de los ingresos que queda`() {
        assertEquals(Liquid.FULL, Liquid.levelFor(1000, 0), 0.0001f)
        assertEquals(Liquid.FULL / 2, Liquid.levelFor(1000, 500), 0.0001f)
        assertEquals(Liquid.LEAST, Liquid.levelFor(100_000, 99_999), 0.0001f)
        for ((income, spent) in listOf(0L to 0L, 0L to 500L, 1000L to 1000L, 1000L to 5000L)) {
            assertEquals(0f, Liquid.levelFor(income, spent), 0f)
        }
    }

    @Test fun `el agua se calma en su nivel y nunca se sale`() {
        // Cuadros normales, a 120 por segundo, y muy lentos; con golpes fuertes e inclinación al máximo.
        for (frame in listOf(1f / 120, 1f / 60, 0.3f)) for (level in listOf(0f, 0.06f, 0.5f, Liquid.FULL)) {
            val water = Liquid()
            water.fillTo(level)
            var frames = 0
            repeat(200) {
                if (it % 10 == 0) water.splash(it / 200f, if (it % 20 == 0) 50f else -50f)
                water.lean(if (it % 3 == 0) 9f else -9f)
                water.step(frame)
                for (i in 0 until Liquid.COLUMNS) assertTrue(water.surface(i) in 0f..1f)
            }
            water.lean(0f)
            while (!water.calm && frames < 2000) { water.step(frame); frames++ }
            assertTrue("no se calmó con cuadros de $frame", water.calm)
            assertEquals(level, water.surface(0), 0.003f)
        }
    }

    @Test fun `el agua va hacia el lado mas bajo y sin animaciones aparece quieta`() {
        val water = Liquid()
        water.fillTo(0.5f)
        water.lean(0.5f)
        repeat(2000) { water.step(1f / 60) }
        assertTrue(water.surface(0) > water.surface(Liquid.COLUMNS - 1) + 0.05f)
        water.fillTo(0.3f)
        water.settle()
        assertTrue(water.calm)
        assertEquals(0.3f, water.surface(0), 0f)
        assertEquals(0.3f, water.surface(Liquid.COLUMNS - 1), 0f)
    }

    @Test fun `la historia del mes cuenta lo que paso`() {
        fun out(day: Int, cents: Long, category: Long) = StoryEntry("2026-12-%02d".format(day), cents, category, false)
        val story = MonthStory.of(
            YearMonth.of(2026, 12),
            listOf(StoryEntry("2026-12-01", 100_000, 9, true), out(1, 10_000, 1), out(15, 20_000, 2), out(15, 15_000, 1), out(31, 5_000, 2)),
            before = 40_000, saved = 7_000,
        )!!
        assertEquals(listOf(50_000L, 100_000L, 50_000L), listOf(story.spent, story.income, story.left))
        // Empatan a 25 000: gana siempre la misma.
        assertEquals(1L to 50, story.starCategory to story.starPercent)
        assertEquals(LocalDate.of(2026, 12, 15) to 35_000L, story.dearestDay to story.dearestCents)
        assertEquals(5 to 3, story.entries to story.daysNoted)
        assertEquals(25, story.changePercent)
        assertEquals(50, story.leftPercent)
        assertEquals(31, story.byDay.size)
        assertEquals(35_000L, story.byDay[14])
    }

    @Test fun `la historia no inventa comparaciones y no sale sin gastos`() {
        val month = YearMonth.of(2026, 12)
        val income = StoryEntry("2026-12-01", 100, 9, true)
        assertNull(MonthStory.of(month, emptyList(), 0, 0))
        assertNull(MonthStory.of(month, listOf(income), 500, 0))
        val over = MonthStory.of(month, listOf(income, StoryEntry("2026-12-02", 300, 1, false)), 0, 0)!!
        assertNull(over.changePercent)
        assertNull(over.leftPercent)
        assertEquals(-200L, over.left)
    }

    @Test fun `la tarjeta de la historia sale los primeros siete dias`() {
        assertEquals(YearMonth.of(2026, 12), MonthStory.due(LocalDate.of(2027, 1, 1), ""))
        assertEquals(YearMonth.of(2026, 12), MonthStory.due(LocalDate.of(2027, 1, 7), "2026-11"))
        assertNull(MonthStory.due(LocalDate.of(2027, 1, 8), ""))
        assertNull(MonthStory.due(LocalDate.of(2027, 1, 3), "2026-12"))
    }

    private fun noted(vararg dates: String) = dates.toList()

    @Test fun `la racha sigue viva hasta medianoche y se corta al faltar un dia`() {
        val today = LocalDate.of(2027, 1, 2)
        val days = noted("2026-12-30", "2026-12-31", "2027-01-01")
        assertEquals(Streak(3, false, listOf(false, false, false, true, true, true, false)), Streak.of(days, today))
        assertEquals(4 to true, Streak.of(days + "2027-01-02", today).let { it.days to it.today })
        assertEquals(0, Streak.of(days, today.plusDays(1)).days)
        assertEquals(0, Streak.of(emptyList(), today).days)
        // Una fecha futura no suma.
        assertEquals(3, Streak.of(days + "2027-01-03", today).days)
    }

    @Test fun `la meta solo se alcanza el dia en que se cumple`() {
        val today = LocalDate.of(2026, 12, 22)
        fun run(count: Int, from: Long = 0) = Streak.of((0 until count).map { today.minusDays(it + from).toString() }, today).goal
        assertEquals(listOf(null, 7, null, 30, 100), listOf(6, 7, 8, 30, 100).map { run(it) })
        assertNull(run(7, from = 1))
    }

    @Test fun `el calor de los dias no se apaga con un pago grande`() {
        val month = YearMonth.of(2027, 2)
        val days = DayHeat.byDay(month, listOf("2027-02-01" to 800_000L, "2027-02-03" to 5_000L, "2027-02-03" to 3_000L, "2027-03-01" to 9L))
        assertEquals(28, days.size)
        assertEquals(listOf(800_000L, 0L, 8_000L), days.take(3))
        assertEquals(1f, DayHeat.intensity(days[0], days.max()))
        assertEquals(0.1f, DayHeat.intensity(days[2], days.max()), 0.001f)
        assertEquals(0f, DayHeat.intensity(0, days.max()))
        assertEquals(0f, DayHeat.intensity(0, 0))
    }

    @Test fun `las copias llevan la racha y las viejas la dejan en null`() {
        val with = good.copy(notedDays = listOf(NotedDay("2026-12-19"), NotedDay("2026-12-20", noSpending = true)))
        assertEquals(with, BackupFormat.decode(BackupFormat.encode(with)))
        assertNull(BackupFormat.decode(BackupFormat.encode(good.copy(version = 6))).notedDays)
        assertThrows(InvalidBackupException::class.java) { BackupFormat.decode(BackupFormat.encode(good.copy(notedDays = listOf(NotedDay("ayer"))))) }
    }

    @Test fun `lo que se anota nunca queda con fecha futura`() {
        val today = LocalDate.of(2026, 12, 22)
        assertTrue(EntryDate.isAllowed(today, today))
        assertTrue(EntryDate.isAllowed(today.minusYears(1), today))
        assertFalse(EntryDate.isAllowed(today.plusDays(1), today))
        assertEquals(today, EntryDate.inMonth(YearMonth.of(2026, 12), today))
        assertEquals(today, EntryDate.inMonth(YearMonth.of(2027, 2), today))
        assertEquals(LocalDate.of(2026, 11, 30), EntryDate.inMonth(YearMonth.of(2026, 11), today))
    }

    @Test fun `la copia admite ingresos fijos pero no categorias que no existen`() {
        val salary = Recurring(1, "Sueldo", 2_500_000, 2, 15, "2026-12")
        val with = good.copy(recurring = listOf(salary))
        assertEquals(with, BackupFormat.decode(BackupFormat.encode(with)))
        assertThrows(InvalidBackupException::class.java) {
            BackupFormat.decode(BackupFormat.encode(good.copy(recurring = listOf(salary.copy(categoryId = 99)))))
        }
    }

    @Test fun `el gasto fijo avisa solo el dia que toca y si aun no se anoto`() {
        val december = YearMonth.of(2026, 12)
        fun due(day: Int, date: String, first: YearMonth = december, last: YearMonth? = null) = Recurrence.isDue(day, first, last, LocalDate.parse(date))
        assertTrue(due(28, "2026-12-28"))
        assertFalse(due(28, "2026-12-27"))
        assertTrue(due(31, "2027-02-28"))
        assertFalse(due(28, "2026-11-28"))
        assertFalse(due(28, "2026-12-28", last = december))
        assertTrue(due(1, "2027-01-01", last = december))
    }

    @Test fun `cada nivel de un limite avisa una vez al mes`() {
        val near = mapOf(1L to BudgetLevel.NEAR)
        val over = mapOf(1L to BudgetLevel.OVER, 2L to BudgetLevel.OVER)
        assertEquals(setOf(1L), BudgetNotices.fresh(emptySet(), "2026-12", near))
        val first = BudgetNotices.remember(emptySet(), "2026-12", near)
        assertTrue(BudgetNotices.fresh(first, "2026-12", near).isEmpty())
        assertEquals(setOf(1L, 2L), BudgetNotices.fresh(first, "2026-12", over))
        val second = BudgetNotices.remember(first, "2026-12", over)
        // Borrar un gasto y volver a pasar no avisa otra vez, ni al bajar del límite.
        assertTrue(BudgetNotices.fresh(BudgetNotices.remember(second, "2026-12", emptyMap()), "2026-12", over).isEmpty())
        assertTrue(BudgetNotices.fresh(second, "2026-12", mapOf(2L to BudgetLevel.NEAR)).isEmpty())
        assertEquals(setOf(1L), BudgetNotices.fresh(second, "2027-01", near))
        assertEquals(1, BudgetNotices.remember(second, "2027-01", near).size)
    }

    @Test fun `los totales se ven en dolares sin topes ni errores con cero`() {
        assertEquals(10000L, Exchange.inDollars(366243, 366243))
        assertEquals(-2730L, Exchange.inDollars(-100000, 366243))
        assertEquals(0L, Exchange.inDollars(0, 366243))
        assertEquals(10 * Money.MAX_CENTS, Exchange.inDollars(10 * Money.MAX_CENTS, 10000))
    }
}
