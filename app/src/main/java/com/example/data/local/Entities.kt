package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exclusions")
data class ExclusionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val pattern: String,
    val label: String,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "clean_history")
data class CleanHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val moduleSummary: String,
    val itemsDeleted: Int,
    val bytesReclaimed: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val isScheduled: Boolean = false
)

@Entity(tableName = "schedule_config")
data class ScheduleConfigEntity(
    @PrimaryKey val id: Int = 1,
    val isEnabled: Boolean = false,
    val intervalHours: Int = 24,
    val preferredHour: Int = 3,
    val preferredMinute: Int = 0,
    val requireCharging: Boolean = true,
    val requireIdle: Boolean = false,
    val includeSystemJunk: Boolean = true,
    val includeAppCache: Boolean = true,
    val includeEmptyFolders: Boolean = true,
    val lastRunTimestamp: Long = 0L
)

@Entity(tableName = "notification_stats")
data class NotificationStatEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val countTotal: Int = 0,
    val countLast24h: Int = 0,
    val lastPostedAt: Long = System.currentTimeMillis()
)
