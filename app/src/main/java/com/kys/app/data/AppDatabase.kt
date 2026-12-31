package com.kys.app.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: String, // "DEBIT" or "CREDIT"
    val merchant: String,
    val category: String = "Uncategorized",
    val accountHint: String = "",
    val refNumber: String = "",
    val source: String, // "SMS", "UPI APP", or "CASH"
    val rawMessage: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "merchant_rules")
data class MerchantRule(
    @PrimaryKey val merchantKey: String,
    val category: String
)

@Entity(tableName = "quick_categories")
data class QuickCategory(
    @PrimaryKey val name: String,
    val showInNotification: Boolean = false
)

@Dao
interface KysDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE timestamp >= :since ORDER BY timestamp DESC")
    suspend fun getRecentTransactions(since: Long): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :txId")
    suspend fun deleteTransactionById(txId: Long)

    @Query("UPDATE transactions SET category = :category WHERE id = :txId")
    suspend fun updateCategoryById(txId: Long, category: String)

    @Query("SELECT * FROM merchant_rules WHERE merchantKey = :key LIMIT 1")
    suspend fun getRule(key: String): MerchantRule?

    @Query("SELECT * FROM merchant_rules")
    suspend fun getAllRulesOnce(): List<MerchantRule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveRule(rule: MerchantRule)

    @Query("SELECT * FROM quick_categories ORDER BY name ASC")
    fun getAllCategories(): Flow<List<QuickCategory>>

    @Query("SELECT * FROM quick_categories ORDER BY name ASC")
    suspend fun getAllCategoriesOnce(): List<QuickCategory>

    @Query("SELECT name FROM quick_categories WHERE showInNotification = 1 LIMIT 3")
    suspend fun getNotificationChipCategories(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(cat: QuickCategory)

    @Query("SELECT COUNT(*) FROM quick_categories")
    suspend fun countCategories(): Int
}

@Database(
    entities = [TransactionEntity::class, MerchantRule::class, QuickCategory::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): KysDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kys_offline_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
