package com.rattle.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TodaySessionDao {

    @Query("SELECT * FROM today_sessions WHERE is_active = 1 LIMIT 1")
    fun getActiveSessionFlow(): Flow<TodaySessionEntity?>

    @Query("SELECT * FROM today_sessions WHERE is_active = 1 LIMIT 1")
    suspend fun getActiveSession(): TodaySessionEntity?

    @Query("SELECT * FROM today_sessions WHERE start_time >= :sinceTimestamp ORDER BY start_time ASC")
    fun getSessionsSinceFlow(sinceTimestamp: Long): Flow<List<TodaySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: TodaySessionEntity): Long

    @Update
    suspend fun updateSession(session: TodaySessionEntity)

    @Query("UPDATE today_sessions SET is_active = 0, end_time = :endTime WHERE is_active = 1")
    suspend fun stopActiveSessions(endTime: Long = System.currentTimeMillis())

    @Query("UPDATE today_sessions SET elapsed_seconds = :seconds WHERE id = :id")
    suspend fun updateElapsedSeconds(id: Long, seconds: Long)

    @Delete
    suspend fun deleteSession(session: TodaySessionEntity)

    @Query("DELETE FROM today_sessions")
    suspend fun deleteAllSessions()
}
