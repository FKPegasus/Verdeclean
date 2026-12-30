package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VerdeDao {
    // Exclusions
    @Query("SELECT * FROM exclusions ORDER BY createdAt DESC")
    fun observeExclusions(): Flow<List<ExclusionEntity>>

    @Query("SELECT * FROM exclusions ORDER BY createdAt DESC")
    suspend fun getAllExclusions(): List<ExclusionEntity>

    @Query("SELECT * FROM exclusions WHERE isEnabled = 1")
    suspend fun getActiveExclusions(): List<ExclusionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExclusion(entry: ExclusionEntity)

    @Update
    suspend fun updateExclusion(entry: ExclusionEntity)

    @Delete
    suspend fun deleteExclusion(entry: ExclusionEntity)

    @Query("SELECT COUNT(*) FROM exclusions")
    suspend fun countExclusions(): Int

    // History
    @Query("SELECT * FROM clean_history ORDER BY timestamp DESC LIMIT 50")
    fun observeHistory(): Flow<List<CleanHistoryEntity>>

    @Query("SELECT COALESCE(SUM(bytesReclaimed), 0) FROM clean_history")
    fun observeTotalReclaimed(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: CleanHistoryEntity)

    @Query("DELETE FROM clean_history WHERE timestamp < :cutoffMillis")
    suspend fun deleteHistoryOlderThan(cutoffMillis: Long)

    @Query("DELETE FROM clean_history")
    suspend fun clearHistory()

    // Schedule config
    @Query("SELECT * FROM schedule_config WHERE id = 1")
    fun observeSchedule(): Flow<ScheduleConfigEntity?>

    @Query("SELECT * FROM schedule_config WHERE id = 1")
    suspend fun getSchedule(): ScheduleConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(config: ScheduleConfigEntity)

    // Notification spam stats
    @Query("SELECT * FROM notification_stats ORDER BY countTotal DESC LIMIT 40")
    fun observeNotificationStats(): Flow<List<NotificationStatEntity>>

    @Query("SELECT * FROM notification_stats WHERE packageName = :pkg LIMIT 1")
    suspend fun getNotificationStat(pkg: String): NotificationStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotificationStat(stat: NotificationStatEntity)

    @Query("DELETE FROM notification_stats")
    suspend fun clearNotificationStats()
}
