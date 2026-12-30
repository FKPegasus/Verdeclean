package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.CleanerPreferencesStore
import com.example.data.local.CleanerSettings
import com.example.data.local.VerdeDatabase
import com.example.data.local.VerdeRepository
import com.example.engine.CleanerRules
import com.example.engine.ShizukuBridge
import com.example.engine.SystemMaintenanceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Monitor real de desinstalaciones (`ACTION_PACKAGE_REMOVED`):
 * detecta carpetas huérfanas del paquete eliminado en Android/data, Android/obb, sandbox o root
 * (si corresponde), y notifica o elimina automáticamente según los ajustes del usuario.
 */
class UninstallMonitorReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_PACKAGE_REMOVED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
        val pkg = intent.data?.schemeSpecificPart ?: return
        if (!CleanerRules.isValidPackageName(pkg) || pkg == context.packageName) return
        if (CleanerRules.isProtectedSystemPackageName(pkg)) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val settings = CleanerPreferencesStore(appContext).getCurrent()
                if (!settings.corpseUninstallMonitor) return@launch

                val repo = VerdeRepository(VerdeDatabase.getInstance(appContext).verdeDao())
                val exclusions = repo.getActiveExclusions().filter { it.isEnabled }
                fun isExcluded(path: String) = exclusions.any { CleanerRules.matchesExclusionPattern(path, it.pattern) }

                val foundPaths = LinkedHashSet<Pair<String, String>>() // path to mode ("DIRECT", "SHIZUKU", "ROOT")
                val sandboxCandidate = File(appContext.filesDir, "verdeclean_sandbox/Android_data/$pkg")
                if (sandboxCandidate.exists() && !isExcluded(sandboxCandidate.absolutePath)) {
                    foundPaths.add(sandboxCandidate.absolutePath to "DIRECT")
                }

                val shizukuAllowed = ShizukuBridge.isReady() &&
                    settings.useShizukuAccess != CleanerSettings.CHOICE_DISABLED
                if (shizukuAllowed) {
                    val dataPaths = buildList {
                        if (settings.corpseFilterPublicAppData) add("/storage/emulated/0/Android/data/$pkg")
                        if (settings.corpseFilterObbResources) add("/storage/emulated/0/Android/obb/$pkg")
                        if (settings.corpseFilterPublicMedia) add("/storage/emulated/0/Android/media/$pkg")
                    }
                    for (p in dataPaths) {
                        if (isExcluded(p)) continue
                        val existsRes = ShizukuBridge.runCommand(appContext, "test -e '$p' && echo EXISTS")
                        if (existsRes.success && existsRes.output.contains("EXISTS")) {
                            foundPaths.add(p to "SHIZUKU")
                        }
                    }
                }

                if (foundPaths.isEmpty()) return@launch

                if (settings.corpseAutoDelete) {
                    val maintenance = SystemMaintenanceEngine(appContext)
                    var removedCount = 0
                    for ((path, mode) in foundPaths) {
                        if (!CleanerRules.isSafeDeletablePath(path)) continue
                        val ok = when (mode) {
                            "DIRECT" -> File(path).deleteRecursively()
                            "SHIZUKU" -> ShizukuBridge.deletePath(appContext, path)
                            "ROOT" -> maintenance.deleteRootPath(path)
                            else -> false
                        }
                        if (ok) removedCount++
                    }
                    if (removedCount > 0) {
                        repo.logClean(
                            moduleSummary = "Monitor al desinstalar ($pkg)",
                            itemsDeleted = removedCount,
                            bytesReclaimed = 0L,
                            isScheduled = true
                        )
                        if (settings.notificationsChoice != CleanerSettings.CHOICE_DECLINED) {
                            NotificationHelper.showOrphanDetected(appContext, pkg, removedCount, autoDeleted = true)
                        }
                    }
                } else if (settings.notificationsChoice != CleanerSettings.CHOICE_DECLINED) {
                    NotificationHelper.showOrphanDetected(appContext, pkg, foundPaths.size, autoDeleted = false)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BatchCacheCancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        CacheCleanAccessibilityService.cancelBatch(context.applicationContext)
    }
}
