package com.ericksv.gastos

import com.ericksv.gastos.data.Access
import com.ericksv.gastos.data.AccountCopies
import com.ericksv.gastos.data.AccountException
import com.ericksv.gastos.data.AccountMemory
import com.ericksv.gastos.data.AccountState
import com.ericksv.gastos.data.Backup
import com.ericksv.gastos.data.BackupFormat
import com.ericksv.gastos.data.Category
import com.ericksv.gastos.data.CopyProblem
import com.ericksv.gastos.data.DriveCopies
import com.ericksv.gastos.data.InvalidBackupException
import com.ericksv.gastos.data.Movement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

class AccountTest {
    private val drive = FakeDrive()

    @After fun close() = drive.close()

    private inner class Phone(var data: Backup = backup()) : AccountMemory, Access {
        override val account = MutableStateFlow(AccountState())
        override fun updateAccount(change: (AccountState) -> AccountState) { account.value = change(account.value) }
        var token = "bueno"
        var renewed = "bueno"
        var day: LocalDate = LocalDate.of(2026, 12, 20)
        override suspend fun token() = token
        override suspend fun expired(token: String) { this.token = renewed }
        val copies = AccountCopies(
            this,
            { chosen -> DriveCopies(if (chosen == null) this else object : Access {
                override suspend fun token() = chosen
                override suspend fun expired(token: String) = Unit
            }, drive.base) },
            { BackupFormat.encode(data) }, { day },
        )
    }

    private fun backup(vararg cents: Long) = Backup(
        BackupFormat.APP, BackupFormat.VERSION, BackupFormat.CURRENCY,
        listOf(Category(1, "Comida ñ", false), Category(2, "Sueldo", true)),
        cents.mapIndexed { i, c -> Movement(i + 1L, c, false, 1, "2026-12-19", "café — ¡sí!") }, emptyList(),
    )

    private fun problem(block: suspend () -> Unit) =
        assertThrows(AccountException::class.java) { runBlocking { block() } }.problem

    @Test fun `guarda y recupera datos identicos`() = runBlocking {
        val phone = Phone(backup(100, 250))
        phone.copies.connect("bueno")
        phone.copies.save()
        assertEquals("prueba@example.com", phone.account.value.email)
        assertEquals(drive.files.single().created.toString(), phone.account.value.savedAt)
        assertEquals(phone.data, phone.copies.read(phone.copies.list().single()))
    }

    @Test fun `no sube dos veces lo mismo`() = runBlocking {
        val phone = Phone(backup(100))
        phone.copies.connect("bueno")
        repeat(3) { phone.copies.save() }
        assertEquals(1, drive.files.size)
    }

    @Test fun `sin sesion no sube nada`() = runBlocking {
        Phone(backup(100)).copies.save()
        assertTrue(drive.files.isEmpty())
    }

    @Test fun `un telefono vacio no sube ni borra antes de elegir`() = runBlocking {
        val old = Phone(backup(100, 200)).apply { copies.connect("bueno"); copies.save() }
        val good = drive.files.single()
        val new = Phone()
        new.copies.connect("bueno")
        assertTrue(new.account.value.mustChoose)
        new.copies.save()
        assertEquals(listOf(good), drive.files)
        // Aunque decida seguir con el teléfono vacío el mismo día, la copia buena sigue ahí.
        new.copies.chosen()
        new.copies.save()
        new.data = backup(5)
        new.copies.save()
        assertEquals(2, drive.files.size)
        assertEquals(old.data, new.copies.read(new.copies.list().last()))
    }

    @Test fun `volver a entrar con los mismos datos no pregunta`() = runBlocking {
        val phone = Phone(backup(100)).apply { copies.connect("bueno"); copies.save() }
        phone.copies.signOut()
        assertNull(phone.account.value.email)
        assertEquals(1, drive.files.size)
        phone.copies.connect("bueno")
        assertFalse(phone.account.value.mustChoose)
    }

    @Test fun `si google pide entrar otra vez en el mismo telefono no pregunta`() = runBlocking {
        val phone = Phone(backup(100)).apply { copies.connect("bueno"); copies.save() }
        phone.data = backup(100, 200)
        phone.copies.connect("bueno")
        assertFalse(phone.account.value.mustChoose)
        phone.copies.save()
        assertEquals(1, drive.files.size)
        assertEquals(phone.data, phone.copies.read(phone.copies.list().single()))
    }

    @Test fun `conserva la ultima copia de cada uno de los diez dias mas recientes`() = runBlocking {
        val phone = Phone().apply { copies.connect("bueno") }
        for (i in 1L..12L) {
            phone.day = LocalDate.of(2026, 12, i.toInt())
            phone.data = backup(i); phone.copies.save()
            phone.data = backup(i, i); phone.copies.save()
        }
        val kept = phone.copies.list()
        assertEquals((3..12).map { "2026-12-%02d".format(it) }.reversed(), kept.map { it.day })
        assertEquals(backup(12, 12), phone.copies.read(kept.first()))
    }

    @Test fun `renueva el acceso vencido y pide entrar si no se puede`() = runBlocking {
        val phone = Phone(backup(100)).apply { copies.connect("bueno"); token = "vencido" }
        phone.copies.save()
        assertEquals(1, drive.files.size)
        phone.token = "vencido"; phone.renewed = "vencido"; phone.data = backup(1)
        assertEquals(CopyProblem.SIGN_IN, problem { phone.copies.save() })
        assertEquals(CopyProblem.SIGN_IN, phone.account.value.problem)
    }

    @Test fun `los fallos no pierden la copia anterior y se borran al lograrlo`() = runBlocking {
        val phone = Phone(backup(100)).apply { copies.connect("bueno"); copies.save() }
        val saved = phone.account.value.savedAt
        phone.data = backup(100, 200)
        fun check(expected: CopyProblem) {
            assertEquals(expected, phone.account.value.problem)
            assertEquals(saved, phone.account.value.savedAt)
            assertEquals(1, drive.files.size)
        }
        drive.failUpload = 403 to "storageQuotaExceeded"
        assertEquals(CopyProblem.FULL, problem { phone.copies.save() }); check(CopyProblem.FULL)
        drive.failUpload = 403 to "accessNotConfigured"
        assertEquals(CopyProblem.SETUP, problem { phone.copies.save() }); check(CopyProblem.SETUP)
        drive.failUpload = 503 to "backendError"
        assertThrows(IOException::class.java) { runBlocking { phone.copies.save() } }; check(CopyProblem.WAITING)
        drive.failUpload = null; drive.cutUpload = true
        assertThrows(IOException::class.java) { runBlocking { phone.copies.save() } }; check(CopyProblem.WAITING)
        drive.cutUpload = false
        phone.copies.save()
        assertNull(phone.account.value.problem)
    }

    @Test fun `sin internet avisa que lo intentara despues`() {
        val phone = Phone(backup(100))
        runBlocking { phone.copies.connect("bueno") }
        drive.close()
        assertThrows(IOException::class.java) { runBlocking { phone.copies.save() } }
        assertEquals(CopyProblem.WAITING, phone.account.value.problem)
    }

    @Test fun `rechaza una copia danada`() = runBlocking {
        val phone = Phone(backup(100)).apply { copies.connect("bueno"); copies.save() }
        drive.files.single().content = "{".toByteArray()
        val copy = phone.copies.list().single()
        assertThrows(InvalidBackupException::class.java) { runBlocking { phone.copies.read(copy) } }
        Unit
    }
}
