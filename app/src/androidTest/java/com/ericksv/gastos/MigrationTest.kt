package com.ericksv.gastos

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ericksv.gastos.data.GastosDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), GastosDatabase::class.java)

    @Test fun actualizarConservaLosDatos() {
        helper.createDatabase("migracion", 1).use { db ->
            db.execSQL("INSERT INTO categories (id, name, isIncome, archived) VALUES (1, 'Comida', 0, 0)")
            db.execSQL("INSERT INTO recurring (id, name, amountCents, categoryId, day, firstMonth, active) VALUES (1, 'Renta', 500, 1, 1, '2026-12', 1)")
            db.execSQL("INSERT INTO movements (id, amountCents, isIncome, categoryId, date, note, recurringId, recurringMonth) VALUES (1, 1250, 0, 1, '2026-12-19', 'pan', 1, '2026-12')")
        }
        helper.runMigrationsAndValidate("migracion", 5, true).use { db ->
            db.query("SELECT amountCents, note, recurringId, usdCents, rate FROM movements").use {
                assertTrue(it.moveToFirst())
                assertEquals(1250L, it.getLong(0))
                assertEquals("pan", it.getString(1))
                assertEquals(1L, it.getLong(2))
                assertTrue(it.isNull(3) && it.isNull(4))
            }
            db.query("SELECT amountCents, inUsd FROM recurring").use {
                assertTrue(it.moveToFirst())
                assertEquals(listOf(500L, 0L), listOf(it.getLong(0), it.getLong(1)))
            }
        }
    }

    @Test fun actualizarDesdeLaTresConservaLosAhorros() {
        helper.createDatabase("ahorros", 3).use { db ->
            db.execSQL("INSERT INTO savings (id, amountCents, date, note, usdCents, rate) VALUES (1, 73249, '2026-12-19', 'banco', 2000, 366243)")
        }
        helper.runMigrationsAndValidate("ahorros", 5, true).use { db ->
            db.query("SELECT amountCents, usdCents, rate, isWithdrawal FROM savings").use {
                assertTrue(it.moveToFirst())
                assertEquals(listOf(73249L, 2000L, 366243L, 0L), (0..3).map(it::getLong))
            }
        }
    }

    @Test fun actualizarDeLaCincoALaSeisConservaLasCategorias() {
        helper.createDatabase("iconos", 5).use { db ->
            db.execSQL("INSERT INTO categories (id, name, isIncome, budgetCents, archived) VALUES (7, 'Comida', 0, 5000, 0)")
        }
        helper.runMigrationsAndValidate("iconos", 6, true).use { db ->
            db.query("SELECT name, budgetCents, icon FROM categories WHERE id = 7").use {
                assertTrue(it.moveToFirst())
                assertEquals("Comida", it.getString(0))
                assertEquals(5000L, it.getLong(1))
                assertEquals("", it.getString(2))
            }
        }
    }

    @Test fun actualizarDeLaSeisALaSieteEmpiezaLaRachaEnCero() {
        helper.createDatabase("racha", 6).use { db ->
            db.execSQL("INSERT INTO categories (id, name, isIncome, archived, icon) VALUES (1, 'Comida', 0, 0, '')")
            db.execSQL("INSERT INTO movements (id, amountCents, isIncome, categoryId, date, note) VALUES (1, 1250, 0, 1, '2026-12-19', 'pan')")
        }
        helper.runMigrationsAndValidate("racha", 7, true).use { db ->
            db.query("SELECT amountCents, note FROM movements").use {
                assertTrue(it.moveToFirst())
                assertEquals(1250L to "pan", it.getLong(0) to it.getString(1))
            }
            db.query("SELECT COUNT(*) FROM noted_days").use {
                assertTrue(it.moveToFirst())
                assertEquals(0L, it.getLong(0))
            }
        }
    }
}
