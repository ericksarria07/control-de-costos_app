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

/** Pago mensual. [lastMonth] (AAAA-MM) evita volver a crear uno que la persona borró. [amountCents] está en su propia moneda. */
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

/** Dinero que la persona apartó. No es un gasto: sale de lo que le sobró. Montos igual que en [Movement]. */
@Serializable
@Entity(tableName = "savings", indices = [Index("date")])
data class Saving(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountCents: Long,
    val date: String,
    val note: String = "",
    val usdCents: Long? = null,
    val rate: Long? = null,
)

/** Ingresos menos gastos de un mes (AAAA-MM). */
data class MonthNet(val month: String, val net: Long)

/** Tasa oficial de un día. */
@Entity(tableName = "rates")
data class Rate(@PrimaryKey val date: String, val value: Long)
