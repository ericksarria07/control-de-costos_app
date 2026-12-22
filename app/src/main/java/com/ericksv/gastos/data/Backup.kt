package com.ericksv.gastos.data

import com.ericksv.gastos.domain.Exchange
import com.ericksv.gastos.domain.Money
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth

/** En el formato 1 la moneda podía ser otra; sus montos se leen como córdobas, igual que al actualizar la app. */
@Serializable
data class Backup(
    val app: String,
    val version: Int,
    val currency: String,
    val categories: List<Category>,
    val movements: List<Movement>,
    val recurring: List<Recurring>,
    val savings: List<Saving> = emptyList(),
    val exchanges: List<CurrencyExchange> = emptyList(),
    /** Null en las copias anteriores al formato 7. */
    val notedDays: List<NotedDay>? = null,
)

class InvalidBackupException(message: String) : Exception(message)

object BackupFormat {
    const val APP = "com.ericksv.gastos"
    /** El 8 admite ingresos fijos; las versiones anteriores de la app los rechazarían. */
    const val VERSION = 8
    const val CURRENCY = "NIO"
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
        if (backup.version !in 1..VERSION) {
            throw InvalidBackupException("La copia es de otra versión de la app. Actualízala e inténtalo de nuevo.")
        }
        if (!isConsistent(backup)) throw InvalidBackupException("La copia tiene datos incompletos o dañados.")
        return backup.copy(version = VERSION, currency = CURRENCY)
    }

    private fun dollarsOk(cents: Long, usd: Long?, rate: Long?): Boolean {
        if (usd == null && rate == null) return true
        if (usd == null || rate == null) return false
        return usd in 1..Money.MAX_CENTS && Exchange.isValid(rate) && Exchange.toCordobas(usd, rate) == cents
    }

    private fun isConsistent(b: Backup): Boolean {
        val categories = b.categories.associateBy { it.id }
        val recurringIds = b.recurring.map { it.id }.toSet()
        fun amountOk(cents: Long) = cents in 1..Money.MAX_CENTS
        fun monthOk(text: String) = runCatching { YearMonth.parse(text).toString() == text }.getOrDefault(false)
        fun dateOk(text: String) = runCatching { LocalDate.parse(text).toString() == text }.getOrDefault(false)

        return (b.version == 1 || b.currency == CURRENCY) &&
            categories.size == b.categories.size &&
            recurringIds.size == b.recurring.size &&
            b.movements.map { it.id }.toSet().size == b.movements.size &&
            b.categories.all { it.id > 0 && it.name.isNotBlank() && (it.budgetCents == null || amountOk(it.budgetCents)) } &&
            b.categories.any { !it.isIncome && !it.archived } &&
            b.categories.any { it.isIncome && !it.archived } &&
            b.recurring.all {
                it.id > 0 && it.name.isNotBlank() && amountOk(it.amountCents) && it.day in 1..31 &&
                    it.categoryId in categories &&
                    monthOk(it.firstMonth) && (it.lastMonth == null || monthOk(it.lastMonth))
            } &&
            b.movements.all {
                it.id > 0 && amountOk(it.amountCents) && dateOk(it.date) &&
                    categories[it.categoryId]?.isIncome == it.isIncome &&
                    dollarsOk(it.amountCents, it.usdCents, it.rate) &&
                    (it.recurringId == null || it.recurringId in recurringIds) &&
                    (it.recurringMonth == null || monthOk(it.recurringMonth))
            } &&
            b.savings.map { it.id }.toSet().size == b.savings.size &&
            b.savings.all {
                it.id > 0 && amountOk(it.amountCents) && dateOk(it.date) && dollarsOk(it.amountCents, it.usdCents, it.rate)
            } &&
            b.savings.filter { it.usdCents == null }.sumOf { if (it.isWithdrawal) -it.amountCents else it.amountCents } >= 0 &&
            b.savings.sumOf { (it.usdCents ?: 0) * if (it.isWithdrawal) -1 else 1 } >= 0 &&
            b.exchanges.map { it.id }.toSet().size == b.exchanges.size &&
            b.exchanges.all {
                it.id > 0 && dateOk(it.date) && Exchange.effectiveRate(it.usdCents, it.cordobaCents) != null
            } &&
            b.notedDays.orEmpty().all { dateOk(it.date) } &&
            b.movements.filter { it.recurringId != null && it.recurringMonth != null }
                .groupBy { it.recurringId to it.recurringMonth }.all { it.value.size == 1 }
    }
}
