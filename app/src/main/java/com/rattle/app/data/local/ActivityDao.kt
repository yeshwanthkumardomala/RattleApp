package com.rattle.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {

    @Query("SELECT * FROM activities ORDER BY timestamp DESC")
    fun getAllActivitiesFlow(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE date_key = :dateKey ORDER BY timestamp DESC")
    fun getActivitiesForDateFlow(dateKey: String): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE date_key = :dateKey AND day_closed = 0 ORDER BY timestamp DESC")
    fun getActiveDayZeroActivitiesFlow(dateKey: String): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE project_id = :projectId ORDER BY timestamp ASC")
    fun getActivitiesForProjectFlow(projectId: Long): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE type = 'ACCOMPLISHMENT' OR type = 'MILESTONE' ORDER BY timestamp DESC")
    fun getLifeChangelogFlow(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE type IN ('JOURNAL', 'TASK', 'NOTE', 'IDEA') ORDER BY timestamp DESC")
    fun getJournalAndTasksFlow(): Flow<List<ActivityEntity>>

    @Query("SELECT COUNT(*) FROM activities WHERE date_key = :dateKey AND type = 'ACCOMPLISHMENT'")
    suspend fun getAccomplishmentCountForDate(dateKey: String): Int

    @Query("SELECT * FROM activities WHERE timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    fun getActivitiesSinceFlow(sinceTimestamp: Long): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE content LIKE '%' || :query || '%' OR project_name LIKE '%' || :query || '%' OR type LIKE '%' || :query || '%' ORDER BY timestamp DESC")
    suspend fun searchActivities(query: String): List<ActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(activity: ActivityEntity): Long

    @Update
    suspend fun updateActivity(activity: ActivityEntity)

    @Delete
    suspend fun deleteActivity(activity: ActivityEntity)

    @Query("UPDATE activities SET is_completed = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    @Query("UPDATE activities SET day_closed = 1 WHERE date_key = :dateKey")
    suspend fun closeDay(dateKey: String)

    @Query("DELETE FROM activities")
    suspend fun deleteAllActivities()
}
