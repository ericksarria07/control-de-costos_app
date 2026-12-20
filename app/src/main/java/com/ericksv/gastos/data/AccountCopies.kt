package com.ericksv.gastos.data

import com.ericksv.gastos.domain.CopyHistory
import com.ericksv.gastos.domain.RemoteCopy
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

/**
 * Sesión de Google. Sin [email] no hay sesión. [savedAt] es la última copia confirmada por Drive.
 * Con [mustChoose] no se sube nada: la cuenta ya tenía copias y falta decidir si se recupera una.
 */
@Serializable
data class AccountState(
    val email: String? = null,
    val session: String = "",
    val savedAt: String? = null,
    val mustChoose: Boolean = false,
    val problem: CopyProblem? = null,
) {
    val active get() = email != null && !mustChoose
}

interface AccountMemory {
    val account: StateFlow<AccountState>
    fun updateAccount(change: (AccountState) -> AccountState)
}

/** Guarda y recupera copias en la cuenta de la persona. [drive] abre Drive con el acceso indicado, o con el habitual. */
class AccountCopies(
    private val memory: AccountMemory,
    private val drive: (token: String?) -> DriveCopies,
    private val export: suspend () -> String,
    private val today: () -> LocalDate = LocalDate::now,
) {
    private val lock = Mutex()

    /** Se llama justo después de que la persona da permiso; [token] pertenece a la cuenta que eligió. */
    suspend fun connect(token: String) = lock.withLock {
        val opened = drive(token)
        val email = opened.account()
        val newest = opened.list().maxByOrNull { it.createdTime }
        val same = newest != null && newest.hash == hash(export())
        memory.updateAccount { before ->
            // Google puede pedir entrar otra vez sin que la persona haya cerrado sesión: la última copia es de aquí.
            if (before.active && before.email == email && newest?.session == before.session) before.copy(problem = null)
            else AccountState(
                email, UUID.randomUUID().toString(), savedAt = newest?.createdTime.takeIf { same },
                mustChoose = newest != null && !same,
            )
        }
    }

    /** Sube una copia si algo cambió. No hace nada sin sesión, o si falta elegir qué hacer con las copias anteriores. */
    suspend fun save() = lock.withLock {
        val state = memory.account.value
        if (!state.active) return@withLock
        noting {
            val opened = drive(null)
            val text = export()
            val hash = hash(text)
            val copies = opened.list()
            val newest = copies.maxByOrNull { it.createdTime }
            val saved = if (newest?.hash == hash) newest else opened.upload(text, today().toString(), state.session, hash)
            memory.updateAccount { it.copy(savedAt = saved.createdTime, problem = null) }
            // La copia ya está a salvo: si no se pueden borrar las viejas, se intentará la próxima vez.
            try {
                CopyHistory.surplus((copies + saved).distinctBy { it.id }).forEach { opened.delete(it.id) }
            } catch (_: IOException) {
            } catch (_: AccountException) {
            }
        }
    }

    suspend fun list(): List<RemoteCopy> = noting { drive(null).list().sortedByDescending { it.createdTime } }

    /** Descarga y revisa la copia. No cambia nada en el teléfono. */
    suspend fun read(copy: RemoteCopy): Backup = BackupFormat.decode(noting { drive(null).download(copy.id) })

    /** Ya se decidió: se recuperó una copia o se sigue con lo del teléfono. */
    fun chosen() = memory.updateAccount { it.copy(mustChoose = false) }

    /** No borra las copias ni retira el permiso, porque retirarlo puede borrar la carpeta de la app en Drive. */
    fun signOut() = memory.updateAccount { AccountState() }

    private suspend fun <T> noting(block: suspend () -> T): T = try {
        block()
    } catch (e: IOException) {
        note(CopyProblem.WAITING)
        throw e
    } catch (e: AccountException) {
        note(e.problem)
        throw e
    }

    private fun note(problem: CopyProblem) = memory.updateAccount { if (it.email == null) it else it.copy(problem = problem) }

    private fun hash(text: String) = DriveCopies.digest("SHA-256", text.toByteArray())
}
