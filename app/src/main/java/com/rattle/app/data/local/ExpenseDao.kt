package com.rattle.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.rattle.app.data.model.ExpenseWithWallet
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {

    @Transaction
    @Query("SELECT * FROM expenses ORDER BY timestamp DESC")
    fun getAllExpensesFlow(): Flow<List<ExpenseWithWallet>>

    @Transaction
    @Query("SELECT * FROM expenses WHERE wallet_id = :walletId ORDER BY timestamp DESC")
    fun getExpensesByWalletFlow(walletId: Long): Flow<List<ExpenseWithWallet>>

    @Transaction
    @Query("SELECT * FROM expenses ORDER BY timestamp DESC")
    suspend fun getAllExpenses(): List<ExpenseWithWallet>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getExpenseById(id: Long): ExpenseEntity?

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE timestamp >= :startTime AND timestamp <= :endTime")
    fun getTotalSpentBetweenFlow(startTime: Long, endTime: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE wallet_id = :walletId AND timestamp >= :startTime AND timestamp <= :endTime")
    fun getTotalSpentBetweenByWalletFlow(walletId: Long, startTime: Long, endTime: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE timestamp >= :startTime AND timestamp <= :endTime")
    suspend fun getTotalSpentBetween(startTime: Long, endTime: Long): Double

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE category = :category AND timestamp >= :startTime AND timestamp <= :endTime")
    suspend fun getCategorySpentBetween(category: String, startTime: Long, endTime: Long): Double

    @Query("SELECT category, COALESCE(SUM(amount), 0.0) AS totalAmount, COUNT(*) AS count FROM expenses WHERE timestamp >= :startTime AND timestamp <= :endTime GROUP BY category ORDER BY totalAmount DESC")
    fun getCategorySpendingBetweenFlow(startTime: Long, endTime: Long): Flow<List<CategorySpendTuple>>

    @Query("SELECT * FROM expenses WHERE is_synced = 0 ORDER BY timestamp ASC")
    suspend fun getUnsyncedExpenses(): List<ExpenseEntity>

    @Query("SELECT COUNT(*) FROM expenses WHERE is_synced = 0")
    fun getUnsyncedCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM expenses WHERE is_synced = 0")
    suspend fun getUnsyncedCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>): List<Long>

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("UPDATE expenses SET is_synced = :isSynced, sync_error = :syncError WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, isSynced: Boolean, syncError: String?)

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()
}

data class CategorySpendTuple(
    val category: String,
    val totalAmount: Double,
    val count: Int
)
