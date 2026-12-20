package com.ericksv.gastos.data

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

/** [date] en formato AAAA-MM-DD, que además se ordena bien como texto. */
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
)

/** Pago mensual. [lastMonth] (AAAA-MM) evita volver a crear uno que la persona borró. */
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
)
