package com.example.data.local

import kotlinx.coroutines.flow.Flow

class VerdeRepository(private val dao: VerdeDao) {
    val exclusions: Flow<List<ExclusionEntity>> = dao.observeExclusions()
    val history: Flow<List<CleanHistoryEntity>> = dao.observeHistory()
    val totalReclaimedBytes: Flow<Long> = dao.observeTotalReclaimed()
    val schedule: Flow<ScheduleConfigEntity?> = dao.observeSchedule()
    val notificationStats: Flow<List<NotificationStatEntity>> = dao.observeNotificationStats()

    suspend fun ensureDefaults() {
        if (dao.countExclusions() == 0) {
            val defaults = listOf(
                ExclusionEntity(pattern = "WhatsApp/Backups", label = "Respaldos de WhatsApp"),
                ExclusionEntity(pattern = "msgstore", label = "Bases de chats WhatsApp"),
                ExclusionEntity(pattern = "DCIM/Camera", label = "Fotos de cámara"),
                ExclusionEntity(pattern = "RetroArch/saves", label = "Partidas de emuladores")
            )
            defaults.forEach { dao.insertExclusion(it) }
        }
        if (dao.getSchedule() == null) {
            dao.upsertSchedule(ScheduleConfigEntity())
        }
    }

    suspend fun getAllExclusions(): List<ExclusionEntity> = dao.getAllExclusions()

    suspend fun getActiveExclusions(): List<ExclusionEntity> = dao.getActiveExclusions()

    suspend fun addExclusion(pattern: String, label: String) {
        val trimmed = pattern.trim()
        if (trimmed.isNotEmpty()) {
            dao.insertExclusion(
                ExclusionEntity(
                    pattern = trimmed,
                    label = label.ifBlank { trimmed }
                )
            )
        }
    }

    suspend fun toggleExclusion(entry: ExclusionEntity) {
        dao.updateExclusion(entry.copy(isEnabled = !entry.isEnabled))
    }

    suspend fun removeExclusion(entry: ExclusionEntity) {
        dao.deleteExclusion(entry)
    }

    suspend fun logClean(
        moduleSummary: String,
        itemsDeleted: Int,
        bytesReclaimed: Long,
        isScheduled: Boolean = false
    ) {
        if (itemsDeleted > 0) {
            dao.insertHistory(
                CleanHistoryEntity(
                    moduleSummary = moduleSummary,
                    itemsDeleted = itemsDeleted,
                    bytesReclaimed = bytesReclaimed,
                    isScheduled = isScheduled
                )
            )
        }
    }

    suspend fun pruneHistoryOlderThan(retentionDays: Int) {
        val safeDays = retentionDays.coerceIn(7, 3650).toLong()
        val cutoff = System.currentTimeMillis() - safeDays * 86_400_000L
        dao.deleteHistoryOlderThan(cutoff)
    }

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun saveSchedule(config: ScheduleConfigEntity) {
        dao.upsertSchedule(config)
    }

    suspend fun getSchedule(): ScheduleConfigEntity = dao.getSchedule() ?: ScheduleConfigEntity()

    suspend fun recordNotification(packageName: String, appLabel: String) {
        val now = System.currentTimeMillis()
        val existing = dao.getNotificationStat(packageName)
        val withinDay = existing != null && (now - existing.lastPostedAt) < 86_400_000L
        dao.upsertNotificationStat(
            NotificationStatEntity(
                packageName = packageName,
                appLabel = appLabel,
                countTotal = (existing?.countTotal ?: 0) + 1,
                countLast24h = if (withinDay) (existing?.countLast24h ?: 0) + 1 else 1,
                lastPostedAt = now
            )
        )
    }

    suspend fun clearNotificationStats() = dao.clearNotificationStats()
}
