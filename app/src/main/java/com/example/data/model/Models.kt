package com.example.data.model

import android.net.Uri

enum class AppTab(val label: String) {
    HOME("Inicio"),
    CLEANER("Limpiar"),
    CONTROL("Control"),
    SETTINGS("Ajustes")
}

enum class ScanCategory(val label: String, val shortLabel: String) {
    CORPSE("Cadáveres", "Cadáver"),
    SYSTEM("Sistema", "Sistema"),
    DUPLICATE("Deduplicador", "Duplicado"),
    MEDIA("Multimedia y chats", "Media")
}

data class ScanProgressUpdate(
    val category: ScanCategory?,
    val stageTitle: String,
    val detail: String,
    val progress: Float
)

enum class CategoryTaskStatus {
    IDLE,
    QUEUED,
    SCANNING,
    CLEAN,
    HAS_RESULTS
}

data class CategoryTaskState(
    val status: CategoryTaskStatus = CategoryTaskStatus.IDLE,
    val stageTitle: String = "",
    val detail: String = "",
    val progress: Float = 0f,
    val itemCount: Int = 0,
    val totalBytes: Long = 0L
)

data class CleanCandidate(
    val id: String,
    val name: String,
    val displayPath: String,
    val sizeBytes: Long,
    val category: ScanCategory,
    val reason: String,
    val lastModified: Long,
    val uriString: String? = null,
    val filePath: String? = null,
    val isDirectory: Boolean = false,
    val sha256Prefix: String? = null,
    val duplicateGroupId: String? = null,
    val isOriginalInGroup: Boolean = false,
    val isDemoSandbox: Boolean = false,
    val isSelected: Boolean = true,
    val subTag: String? = null, // e.g., "WhatsApp", "Telegram", "Discord", "Borrosa", "Obsoleto", "Similar"
    val accessBackend: CandidateAccessBackend = CandidateAccessBackend.DIRECT,
    val ownerPackageName: String? = null
)

enum class CandidateAccessBackend {
    DIRECT,
    SAF,
    SHIZUKU,
    ROOT
}

data class StorageBreakdown(
    val totalBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val scannedTotalBytes: Long = 0L,
    val appsEstimatedBytes: Long = 0L
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class RamStatus(
    val totalBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val thresholdBytes: Long = 0L,
    val isLowMemory: Boolean = false
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val versionName: String,
    val apkSizeBytes: Long,
    val lastUpdateTime: Long,
    val sourceDir: String?,
    val isSystemApp: Boolean,
    val isDisabled: Boolean = false
)

data class AutoStartWakeApp(
    val label: String,
    val packageName: String,
    val hasBootReceiver: Boolean,
    val hasWakeLock: Boolean,
    val isSystemApp: Boolean
)

data class StorageNode(
    val id: String,
    val name: String,
    val displayPath: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val childCount: Int = 0,
    val uri: Uri? = null,
    val filePath: String? = null,
    val accessBackend: CandidateAccessBackend = CandidateAccessBackend.DIRECT
)

data class SafFolderInfo(
    val uriString: String,
    val displayName: String,
    val grantedAt: Long
)

data class CapabilityStatus(
    val shizukuInstalled: Boolean = false,
    val shizukuRunning: Boolean = false,
    val shizukuPermissionGranted: Boolean = false,
    val shizukuUid: Int = -1,
    val rootBinaryFound: Boolean = false,
    val rootVerifiedGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val notificationListenerEnabled: Boolean = false,
    val safFolders: List<SafFolderInfo> = emptyList(),
    val androidVersion: Int = 0
)

data class CleanResultBanner(
    val itemsDeleted: Int,
    val bytesReclaimed: Long,
    val timestamp: Long = System.currentTimeMillis()
)

data class CommandExecutionLog(
    val title: String,
    val command: String,
    val output: String,
    val executedDirectly: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class DbVacuumResult(
    val sizeBeforeBytes: Long,
    val sizeAfterBytes: Long,
    val freelistPagesBefore: Long,
    val freelistPagesAfter: Long,
    val executedAt: Long = System.currentTimeMillis()
) {
    val savedBytes: Long get() = (sizeBeforeBytes - sizeAfterBytes).coerceAtLeast(0L)
}

enum class AppSortOrder(val label: String) {
    SIZE_DESC("Mayor tamaño"),
    NAME_ASC("A-Z"),
    RECENT_DESC("Más reciente")
}
