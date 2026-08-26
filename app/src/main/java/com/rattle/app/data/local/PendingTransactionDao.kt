package com.rattle.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingTransactionDao {

    @Query("SELECT * FROM pending_transactions WHERE is_handled = 0 ORDER BY timestamp DESC")
    fun getUnhandledPendingTransactionsFlow(): Flow<List<PendingTransactionEntity>>

    @Query("SELECT * FROM pending_transactions WHERE id = :id")
    suspend fun getPendingTransactionById(id: Long): PendingTransactionEntity?

    @Query("SELECT * FROM pending_transactions WHERE raw_sms = :rawSms LIMIT 1")
    suspend fun getPendingTransactionByRawSms(rawSms: String): PendingTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPendingTransaction(tx: PendingTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPendingTransactions(txList: List<PendingTransactionEntity>)

    @Update
    suspend fun updatePendingTransaction(tx: PendingTransactionEntity)

    @Query("UPDATE pending_transactions SET is_handled = 1 WHERE id = :id")
    suspend fun markHandled(id: Long)

    @Query("UPDATE pending_transactions SET is_handled = 1 WHERE is_handled = 0")
    suspend fun markAllHandled()

    @Query("DELETE FROM pending_transactions WHERE id = :id")
    suspend fun deletePendingTransaction(id: Long)

    @Query("DELETE FROM pending_transactions WHERE is_handled = 1")
    suspend fun deleteHandledTransactions()
}
