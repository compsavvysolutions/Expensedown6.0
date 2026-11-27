package com.compsavvy.expensedown.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** One money movement. type = "EXPENSE" | "INCOME". pending = waiting for the user's approval. */
@Entity(tableName = "txns", indices = [Index("dateMillis"), Index("pending")])
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: String,
    val merchant: String,
    val category: String,
    val note: String = "",
    val dateMillis: Long,
    val source: String = "MANUAL",       // MANUAL | SCREENSHOT | NOTIFICATION | SMS | SHARE | RECURRING
    val pending: Boolean = false,
    val needsCheck: Boolean = false,      // amount was doubtful / missing
    val duplicateHint: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/** Remembers the category the user picked for a merchant so the next import is automatic. */
@Entity(tableName = "merchant_rules")
data class MerchantRule(@PrimaryKey val ruleKey: String, val category: String)

@Entity(tableName = "recurring")
data class Recurring(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val category: String,
    val dayOfMonth: Int,
    val lastApplied: String = ""          // "yyyy-MM"
)

@Dao
interface AppDao {
    @Query("SELECT * FROM txns WHERE pending = 0 ORDER BY dateMillis DESC, id DESC")
    fun confirmed(): Flow<List<Txn>>

    @Query("SELECT * FROM txns WHERE pending = 1 ORDER BY dateMillis DESC, id DESC")
    fun pending(): Flow<List<Txn>>

    @Query("SELECT * FROM txns WHERE pending = 0 ORDER BY dateMillis DESC, id DESC")
    suspend fun allConfirmed(): List<Txn>

    @Query("SELECT * FROM txns WHERE id = :id")
    suspend fun byId(id: Long): Txn?

    @Insert suspend fun insert(t: Txn): Long
    @Insert suspend fun insertAll(list: List<Txn>)
    @Update suspend fun update(t: Txn)
    @Delete suspend fun delete(t: Txn)

    @Query("DELETE FROM txns WHERE pending = 1") suspend fun clearPending()
    @Query("DELETE FROM txns") suspend fun wipeTxns()

    @Query(
        "SELECT COUNT(*) FROM txns WHERE merchant = :merchant COLLATE NOCASE AND amount = :amount " +
            "AND type = :type AND dateMillis >= :from AND dateMillis < :to"
    )
    suspend fun countSimilar(merchant: String, amount: Double, type: String, from: Long, to: Long): Int

    @Query("SELECT COUNT(*) FROM txns WHERE amount = :amount AND type = :type AND createdAt >= :since")
    suspend fun countRecent(amount: Double, type: String, since: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveRule(r: MerchantRule)
    @Query("SELECT * FROM merchant_rules WHERE ruleKey = :k") suspend fun rule(k: String): MerchantRule?

    @Query("SELECT * FROM recurring ORDER BY dayOfMonth") fun recurring(): Flow<List<Recurring>>
    @Query("SELECT * FROM recurring") suspend fun recurringList(): List<Recurring>
    @Insert suspend fun insertRecurring(r: Recurring)
    @Update suspend fun updateRecurring(r: Recurring)
    @Delete suspend fun deleteRecurring(r: Recurring)
}

@Database(entities = [Txn::class, MerchantRule::class, Recurring::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "expenses.db").build().also { inst = it }
        }
    }
}
