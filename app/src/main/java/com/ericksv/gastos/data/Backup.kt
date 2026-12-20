package com.ericksv.gastos.data

import com.ericksv.gastos.domain.Money
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency

@Serializable
data class Backup(
    val app: String,
    val version: Int,
    val currency: String,
    val categories: List<Category>,
    val movements: List<Movement>,
    val recurring: List<Recurring>,
)

class InvalidBackupException(message: String) : Exception(message)

object BackupFormat {
    const val APP = "com.ericksv.gastos"
    const val VERSION = 1
    private val json = Json { encodeDefaults = true; prettyPrint = true }

    fun encode(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    /** Revisa todo el archivo antes de que se toque la base de datos. */
    fun decode(text: String): Backup {
        val backup = try {
            json.decodeFromString(Backup.serializer(), text)
        } catch (_: IllegalArgumentException) {
            throw InvalidBackupException("El archivo no es una copia de Mis gastos o está dañado.")
        }
        if (backup.app != APP) throw InvalidBackupException("El archivo no es una copia de Mis gastos.")
        if (backup.version != VERSION) {
            throw InvalidBackupException("La copia es de otra versión de la app. Actualízala e inténtalo de nuevo.")
        }
        if (!isConsistent(backup)) throw InvalidBackupException("La copia tiene datos incompletos o dañados.")
        return backup
    }

    private fun isConsistent(b: Backup): Boolean {
        val categories = b.categories.associateBy { it.id }
        val recurringIds = b.recurring.map { it.id }.toSet()
        fun amountOk(cents: Long) = cents in 1..Money.MAX_CENTS
        fun monthOk(text: String) = runCatching { YearMonth.parse(text).toString() == text }.getOrDefault(false)
        fun dateOk(text: String) = runCatching { LocalDate.parse(text).toString() == text }.getOrDefault(false)

        return runCatching { Currency.getInstance(b.currency) }.isSuccess &&
            categories.size == b.categories.size &&
            recurringIds.size == b.recurring.size &&
            b.movements.map { it.id }.toSet().size == b.movements.size &&
            b.categories.all { it.id > 0 && it.name.isNotBlank() && (it.budgetCents == null || amountOk(it.budgetCents)) } &&
            b.categories.any { !it.isIncome && !it.archived } &&
            b.categories.any { it.isIncome && !it.archived } &&
            b.recurring.all {
                it.id > 0 && it.name.isNotBlank() && amountOk(it.amountCents) && it.day in 1..31 &&
                    categories[it.categoryId]?.isIncome == false &&
                    monthOk(it.firstMonth) && (it.lastMonth == null || monthOk(it.lastMonth))
            } &&
            b.movements.all {
                it.id > 0 && amountOk(it.amountCents) && dateOk(it.date) &&
                    categories[it.categoryId]?.isIncome == it.isIncome &&
                    (it.recurringId == null || it.recurringId in recurringIds) &&
                    (it.recurringMonth == null || monthOk(it.recurringMonth))
            } &&
            b.movements.filter { it.recurringId != null && it.recurringMonth != null }
                .groupBy { it.recurringId to it.recurringMonth }.all { it.value.size == 1 }
    }
}
