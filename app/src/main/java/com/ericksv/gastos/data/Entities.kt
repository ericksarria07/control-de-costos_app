package com.ericksv.gastos.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** [budgetCents] es el límite mensual; null si no tiene. Archivada = ya no se ofrece, pero conserva su historial. */
@Serializable
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isIncome: Boolean,
    val budgetCents: Long? = null,
    val archived: Boolean = false,
    /** Icono elegido (ver CategoryIcons); vacío si se adivina por el nombre. */
    @ColumnInfo(defaultValue = "") val icon: String = "",
)

/**
 * [date] en formato AAAA-MM-DD, que además se ordena bien como texto.
 * [amountCents] es siempre el valor en córdobas. Si se anotó en dólares, [usdCents] es el monto
 * original y [rate] la tasa usada (ver Exchange); si no, ambos son null.
 */
@Serializable
@Entity(
    tableName = "movements",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(Recurring::class, ["id"], ["recurringId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [
        Index("date"),
        Index("categoryId"),
        Index("recurringId", "recurringMonth", unique = true),
    ],
)
data class Movement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountCents: Long,
    val isIncome: Boolean,
    val categoryId: Long,
    val date: String,
    val note: String = "",
    val recurringId: Long? = null,
    val recurringMonth: String? = null,
    val usdCents: Long? = null,
    val rate: Long? = null,
)

/** Ingreso o gasto que se repite cada mes; cuál de los dos es lo dice su categoría. [lastMonth] (AAAA-MM) evita volver a crear uno que la persona borró. [amountCents] está en su propia moneda. */
@Serializable
@Entity(
    tableName = "recurring",
    foreignKeys = [ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("categoryId")],
)
data class Recurring(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountCents: Long,
    val categoryId: Long,
    val day: Int,
    val firstMonth: String,
    val lastMonth: String? = null,
    val active: Boolean = true,
    @ColumnInfo(defaultValue = "0") val inUsd: Boolean = false,
)

/**
 * Dinero que la persona apartó, o que sacó de lo apartado si [isWithdrawal]. No es un gasto ni un ingreso.
 * Montos igual que en [Movement], siempre positivos.
 */
@Serializable
@Entity(tableName = "savings", indices = [Index("date")])
data class Saving(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountCents: Long,
    val date: String,
    val note: String = "",
    val usdCents: Long? = null,
    val rate: Long? = null,
    @ColumnInfo(defaultValue = "0") val isWithdrawal: Boolean = false,
)

/** Cambio de dólares a córdobas si [toCordobas], o al revés. No es un gasto ni un ingreso. */
@Serializable
@Entity(tableName = "exchanges", indices = [Index("date")])
data class CurrencyExchange(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val usdCents: Long,
    val cordobaCents: Long,
    val toCordobas: Boolean,
    val note: String = "",
)

/**
 * Día que cuenta para la racha: se anotó algo ese mismo día. [noSpending] si solo se tocó "Hoy no gasté",
 * que es lo único que se puede deshacer.
 */
@Serializable
@Entity(tableName = "noted_days")
data class NotedDay(@PrimaryKey val date: String, val noSpending: Boolean = false)

/** Lo ahorrado en todos los meses menos los retiros, cada moneda por su lado. */
data class SavingsTotal(val cordobas: Long = 0, val dollars: Long = 0)

/** Ingresos menos gastos de un mes (AAAA-MM). */
data class MonthNet(val month: String, val net: Long)

/** Tasa oficial de un día. */
@Entity(tableName = "rates")
data class Rate(@PrimaryKey val date: String, val value: Long)
