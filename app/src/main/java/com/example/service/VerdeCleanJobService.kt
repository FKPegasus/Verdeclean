package com.example.service

import android.app.job.JobParameters
import android.app.job.JobService
import com.example.data.local.CleanerPreferencesStore
import com.example.data.local.CleanerSettings
import com.example.data.local.VerdeDatabase
import com.example.data.local.VerdeRepository
import com.example.data.model.ScanCategory
import com.example.engine.DeviceTelemetry
import com.example.engine.RealScannerEngine
import com.example.engine.ShizukuBridge
import com.example.engine.SystemMaintenanceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class VerdeCleanJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        serviceScope.launch {
            try {
                val repo = VerdeRepository(VerdeDatabase.getInstance(applicationContext).verdeDao())
                val config = repo.getSchedule()
                if (!config.isEnabled) {
                    jobFinished(params, false)
                    return@launch
                }
                val exclusions = repo.getActiveExclusions()
                val settings = CleanerPreferencesStore(applicationContext).getCurrent()
                val telemetry = DeviceTelemetry(applicationContext)
                val maintenance = SystemMaintenanceEngine(applicationContext)
                val scanner = RealScannerEngine(applicationContext, telemetry, maintenance)

                val scanResult = scanner.runFullScan(
                    exclusions = exclusions,
                    settings = settings
                ) { _ -> }

                val allowedCategories = buildSet {
                    if (config.includeAppCache || config.includeSystemJunk) add(ScanCategory.SYSTEM)
                }
                val targets = scanResult.candidates.filter { item ->
                    item.category in allowedCategories &&
                        (config.includeEmptyFolders || !item.isDirectory)
                }
                var deletedCount = 0
                var reclaimedBytes = 0L
                val shizukuAllowed = ShizukuBridge.isReady() &&
                    settings.useShizukuAccess != CleanerSettings.CHOICE_DISABLED
                if (targets.isNotEmpty()) {
                    val result = scanner.deleteCandidates(
                        candidates = targets,
                        forceStopBeforeClean = settings.appForceStopBeforeClean,
                        shizukuAllowed = shizukuAllowed,
                        rootAllowed = false
                    )
                    deletedCount = result.deletedCount
                    reclaimedBytes = result.reclaimedBytes
                }
                if (config.includeAppCache && shizukuAllowed) {
                    ShizukuBridge.trimCaches(applicationContext)
                }
                if (deletedCount > 0) {
                    repo.logClean(
                        moduleSummary = "Limpieza programada",
                        itemsDeleted = deletedCount,
                        bytesReclaimed = reclaimedBytes,
                        isScheduled = true
                    )
                }
                repo.pruneHistoryOlderThan(settings.historyRetentionDays)
                repo.saveSchedule(config.copy(lastRunTimestamp = System.currentTimeMillis()))

                if (settings.notificationsChoice != CleanerSettings.CHOICE_DECLINED) {
                    NotificationHelper.showScheduledCleanComplete(
                        context = applicationContext,
                        itemsDeleted = deletedCount,
                        reclaimedBytes = reclaimedBytes
                    )
                }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        serviceScope.cancel()
        return true
    }
}
