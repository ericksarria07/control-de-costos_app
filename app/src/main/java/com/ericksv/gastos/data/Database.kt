package com.ericksv.gastos.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ericksv.gastos.domain.CategoryMonth
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface GastosDao {
    @Query("SELECT * FROM categories ORDER BY archived, name COLLATE LOCALIZED")
    fun categories(): Flow<List<Category>>

    @Query("SELECT * FROM movements WHERE date >= :from AND date <= :to ORDER BY date DESC, id DESC")
    fun movements(from: String, to: String): Flow<List<Movement>>

    @Query("SELECT date FROM noted_days") fun notedDays(): Flow<List<String>>
    @Query("SELECT EXISTS(SELECT 1 FROM noted_days WHERE date = :date)") suspend fun isNoted(date: String): Boolean
    @Query("SELECT * FROM noted_days ORDER BY date") suspend fun allNotedDays(): List<NotedDay>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertNoted(items: List<NotedDay>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertNothing(item: NotedDay): Long
    @Query("DELETE FROM noted_days WHERE date = :date AND noSpending = 1") suspend fun undoNothing(date: String)
    @Query("DELETE FROM noted_days") suspend fun clearNotedDays()

    @Query("SELECT * FROM movements") fun everyMovement(): Flow<List<Movement>>
    @Query("SELECT * FROM exchanges") fun everyExchange(): Flow<List<CurrencyExchange>>

    @Query("SELECT * FROM recurring ORDER BY active DESC, day, id")
    fun recurring(): Flow<List<Recurring>>

    @Query("SELECT * FROM movements WHERE id = :id")
    suspend fun movement(id: Long): Movement?

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun category(id: Long): Category?

    @Query(
        "SELECT COALESCE(SUM(amountCents), 0) FROM movements " +
            "WHERE categoryId = :categoryId AND isIncome = 0 AND date >= :from AND date <= :to",
    )
    suspend fun spent(categoryId: Long, from: String, to: String): Long

    @Query(
        "SELECT (SELECT COUNT(*) FROM movements WHERE categoryId = :id) + " +
            "(SELECT COUNT(*) FROM recurring WHERE categoryId = :id)",
    )
    suspend fun categoryUses(id: Long): Int

    @Query("SELECT * FROM categories ORDER BY id") suspend fun allCategories(): List<Category>
    @Query("SELECT * FROM movements ORDER BY id") suspend fun allMovements(): List<Movement>
    @Query("SELECT * FROM recurring ORDER BY id") suspend fun allRecurring(): List<Recurring>

    @Query("SELECT * FROM savings WHERE date >= :from AND date <= :to ORDER BY date DESC, id DESC")
    fun savings(from: String, to: String): Flow<List<Saving>>

    @Query(
        "SELECT substr(date, 1, 7) AS month, SUM(CASE WHEN isIncome THEN amountCents ELSE -amountCents END) AS net " +
            "FROM movements WHERE date >= :from AND date <= :to GROUP BY substr(date, 1, 7)",
    )
    fun monthNets(from: String, to: String): Flow<List<MonthNet>>

    @Query(
        "SELECT substr(date, 1, 7) AS month, categoryId, SUM(amountCents) AS cents FROM movements " +
            "WHERE isIncome = 0 AND date >= :from AND date <= :to GROUP BY substr(date, 1, 7), categoryId",
    )
    fun spending(from: String, to: String): Flow<List<CategoryMonth>>

    @Query(SAVINGS_TOTAL) fun savingsTotalFlow(): Flow<SavingsTotal>
    @Query(SAVINGS_TOTAL) suspend fun savingsTotal(): SavingsTotal

    @Query("SELECT * FROM savings ORDER BY id") suspend fun allSavings(): List<Saving>
    @Insert suspend fun insert(item: Saving): Long
    @Insert suspend fun insertSavings(items: List<Saving>)
    @Update suspend fun update(item: Saving)
    @Delete suspend fun delete(item: Saving)
    @Query("DELETE FROM savings") suspend fun clearSavings()

    @Query("SELECT * FROM exchanges WHERE date >= :from AND date <= :to ORDER BY date DESC, id DESC")
    fun exchanges(from: String, to: String): Flow<List<CurrencyExchange>>

    @Query("SELECT * FROM exchanges WHERE id = :id") suspend fun exchange(id: Long): CurrencyExchange?
    @Query("SELECT * FROM exchanges ORDER BY id") suspend fun allExchanges(): List<CurrencyExchange>
    @Insert suspend fun insert(item: CurrencyExchange): Long
    @Insert suspend fun insertExchanges(items: List<CurrencyExchange>)
    @Update suspend fun update(item: CurrencyExchange)
    @Delete suspend fun delete(item: CurrencyExchange)
    @Query("DELETE FROM exchanges") suspend fun clearExchanges()

    @Query("SELECT * FROM rates WHERE date = :date") suspend fun rate(date: String): Rate?

    /** La del día; si falta, la anterior más cercana, y si no hay, la siguiente. */
    @Query("SELECT * FROM rates ORDER BY date > :date, ABS(julianday(date) - julianday(:date)) LIMIT 1")
    suspend fun nearestRate(date: String): Rate?

    @Query("SELECT * FROM rates ORDER BY date > :date, ABS(julianday(date) - julianday(:date)) LIMIT 1")
    fun nearestRateFlow(date: String): Flow<Rate?>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertRates(items: List<Rate>)

    @Insert suspend fun insert(item: Category): Long
    @Insert suspend fun insert(item: Movement): Long
    @Insert suspend fun insert(item: Recurring): Long

    /** Se ignora si ese pago ya existe en ese mes. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertGenerated(item: Movement): Long

    @Insert suspend fun insertCategories(items: List<Category>)
    @Insert suspend fun insertMovements(items: List<Movement>)
    @Insert suspend fun insertRecurring(items: List<Recurring>)

    @Update suspend fun update(item: Category)
    @Update suspend fun update(item: Movement)
    @Update suspend fun update(item: Recurring)

    @Delete suspend fun delete(item: Category)
    @Delete suspend fun delete(item: Movement)
    @Delete suspend fun delete(item: Recurring)

    @Query("DELETE FROM movements") suspend fun clearMovements()
    @Query("DELETE FROM recurring") suspend fun clearRecurring()
    @Query("DELETE FROM categories") suspend fun clearCategories()

    private companion object {
        const val SAVINGS_TOTAL =
            "SELECT COALESCE(SUM(CASE WHEN usdCents IS NOT NULL THEN 0 WHEN isWithdrawal THEN -amountCents ELSE amountCents END), 0) " +
            "AS cordobas, COALESCE(SUM(CASE WHEN usdCents IS NULL THEN 0 WHEN isWithdrawal THEN -usdCents ELSE usdCents END), 0) " +
            "AS dollars FROM savings"
    }
}

@Database(
    entities = [Category::class, Movement::class, Recurring::class, Rate::class, Saving::class, CurrencyExchange::class, NotedDay::class],
    version = 7,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7),
    ],
)
abstract class GastosDatabase : RoomDatabase() {
    abstract fun dao(): GastosDao

    companion object {
        private val initial = listOf(
            "Comida" to 0, "Transporte" to 0, "Casa" to 0, "Servicios" to 0, "Salud" to 0,
            "Ocio" to 0, "Ropa" to 0, "Suscripciones" to 0, "Otros gastos" to 0,
            "Sueldo" to 1, "Otros ingresos" to 1,
        )

        private val seed = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                initial.forEach { (name, income) ->
                    db.execSQL(
                        "INSERT INTO categories (name, isIncome, archived) VALUES (?, ?, 0)",
                        arrayOf<Any>(name, income),
                    )
                }
            }
        }

        fun open(context: Context): GastosDatabase =
            Room.databaseBuilder(context, GastosDatabase::class.java, "gastos.db").addCallback(seed).build()

        fun inMemory(context: Context): GastosDatabase =
            Room.inMemoryDatabaseBuilder(context, GastosDatabase::class.java).addCallback(seed).build()
    }
}
