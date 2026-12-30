package com.example.engine

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.example.data.model.CapabilityStatus
import com.example.data.model.InstalledAppInfo
import com.example.data.model.RamStatus
import com.example.data.model.SafFolderInfo
import com.example.data.model.StorageBreakdown
import com.example.service.CacheCleanAccessibilityService
import java.io.File

class DeviceTelemetry(private val context: Context) {

    fun readStorageBreakdown(appsBytes: Long = 0L, scannedBytes: Long = 0L): StorageBreakdown {
        return try {
            val dataDir = Environment.getDataDirectory()
            val stat = StatFs(dataDir.path)
            val total = stat.totalBytes
            val avail = stat.availableBytes
            val used = (total - avail).coerceAtLeast(0L)
            StorageBreakdown(
                totalBytes = total,
                availableBytes = avail,
                usedBytes = used,
                scannedTotalBytes = scannedBytes,
                appsEstimatedBytes = appsBytes
            )
        } catch (_: Exception) {
            StorageBreakdown()
        }
    }

    fun readRamStatus(): RamStatus {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            val total = info.totalMem
            val avail = info.availMem
            val used = (total - avail).coerceAtLeast(0L)
            RamStatus(
                totalBytes = total,
                availableBytes = avail,
                usedBytes = used,
                thresholdBytes = info.threshold,
                isLowMemory = info.lowMemory
            )
        } catch (_: Exception) {
            RamStatus()
        }
    }

    @Volatile
    private var rootVerifiedCache: Boolean? = null

    fun setRootVerifiedCache(granted: Boolean) {
        rootVerifiedCache = granted
    }

    fun isRootVerified(): Boolean = rootVerifiedCache == true

    fun readInstalledApps(remotePackages: List<RemotePackageEntry> = emptyList()): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        val merged = LinkedHashMap<String, Pair<String?, Boolean>>()
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            merged.putIfAbsent(pkg, null to false)
        }
        for (remote in remotePackages) {
            merged[remote.packageName] = remote.sourceDir.ifBlank { null } to remote.isSystemApp
        }

        val result = ArrayList<InstalledAppInfo>(merged.size)
        for ((pkg, remoteMeta) in merged) {
            try {
                val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0)
                }
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                val resolvedSource = appInfo.sourceDir ?: remoteMeta.first
                val apkFile = resolvedSource?.let { File(it) }
                val apkSize = if (apkFile != null && apkFile.exists()) apkFile.length() else 0L
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 || remoteMeta.second
                val label = pm.getApplicationLabel(appInfo).toString().ifBlank { pkg }
                result.add(
                    InstalledAppInfo(
                        label = label,
                        packageName = pkg,
                        versionName = pkgInfo.versionName ?: "—",
                        apkSizeBytes = apkSize,
                        lastUpdateTime = pkgInfo.lastUpdateTime,
                        sourceDir = resolvedSource,
                        isSystemApp = isSystem,
                        isDisabled = !appInfo.enabled
                    )
                )
            } catch (_: Exception) {
                // Paquete visible solo vía Shizuku (fuera de queries del manifiesto)
                val apkFile = remoteMeta.first?.let { File(it) }
                val apkSize = if (apkFile != null && apkFile.exists()) apkFile.length() else 0L
                if (remoteMeta.first != null) {
                    result.add(
                        InstalledAppInfo(
                            label = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                            packageName = pkg,
                            versionName = "—",
                            apkSizeBytes = apkSize,
                            lastUpdateTime = apkFile?.lastModified() ?: 0L,
                            sourceDir = remoteMeta.first,
                            isSystemApp = remoteMeta.second,
                            isDisabled = false
                        )
                    )
                }
            }
        }
        return result.sortedByDescending { it.apkSizeBytes }
    }

    fun getInstalledPackageSet(remotePackages: List<RemotePackageEntry> = emptyList()): Set<String> {
        val set = HashSet<String>()
        set.add(context.packageName)
        readInstalledApps(remotePackages).forEach { set.add(it.packageName) }
        remotePackages.forEach { set.add(it.packageName) }
        return set
    }

    fun getRunningPackageNames(): Set<String> {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.runningAppProcesses
                ?.flatMap { it.pkgList?.toList().orEmpty() }
                ?.toSet()
                .orEmpty()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun readCapabilities(shizukuUid: Int = -1): CapabilityStatus {
        val shizukuInstalled = isPackageInstalled(ShizukuBridge.SHIZUKU_PACKAGE)
        val shizukuState = ShizukuBridge.getConnectionState(shizukuInstalled)
        val rootFound = checkRootBinary()
        val a11yEnabled = isAccessibilityServiceEnabled()
        val notifEnabled = isNotificationListenerEnabled()
        val safFolders = getPersistedSafFolders()
        return CapabilityStatus(
            shizukuInstalled = shizukuInstalled,
            shizukuRunning = shizukuState == ShizukuConnectionState.RUNNING_NEEDS_PERMISSION ||
                shizukuState == ShizukuConnectionState.CONNECTED,
            shizukuPermissionGranted = shizukuState == ShizukuConnectionState.CONNECTED,
            shizukuUid = if (shizukuState == ShizukuConnectionState.CONNECTED) shizukuUid else -1,
            rootBinaryFound = rootFound,
            rootVerifiedGranted = rootFound && rootVerifiedCache == true,
            accessibilityEnabled = a11yEnabled,
            notificationListenerEnabled = notifEnabled,
            safFolders = safFolders,
            androidVersion = Build.VERSION.SDK_INT
        )
    }

    private fun isNotificationListenerEnabled(): Boolean {
        return try {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
            flat.contains(context.packageName)
        } catch (_: Exception) {
            false
        }
    }

    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAppNotificationSettings(packageName: String) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching { context.startActivity(intent) }
    }

    fun getPersistedSafFolders(): List<SafFolderInfo> {
        return context.contentResolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .map { perm ->
                val uri = perm.uri
                val name = resolveTreeDisplayName(uri)
                SafFolderInfo(
                    uriString = uri.toString(),
                    displayName = name,
                    grantedAt = perm.persistedTime
                )
            }
    }

    private fun resolveTreeDisplayName(treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            if (docId.contains(":")) {
                docId.substringAfter(":").ifBlank { docId.substringBefore(":") }
            } else {
                docId
            }
        } catch (_: Exception) {
            treeUri.lastPathSegment ?: "Carpeta"
        }
    }

    private fun isPackageInstalled(pkg: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkg, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun checkRootBinary(): Boolean {
        val paths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/system/app/Superuser.apk"
        )
        return paths.any { File(it).exists() }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        return try {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
            val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            val targetName = CacheCleanAccessibilityService::class.java.name
            enabledServices.any {
                it.resolveInfo?.serviceInfo?.name == targetName &&
                    it.resolveInfo?.serviceInfo?.packageName == context.packageName
            }
        } catch (_: Exception) {
            false
        }
    }

    fun openAppDetails(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun triggerUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openStorageSettings() {
        val intent = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun triggerSoftRamReclaim(): RamStatus {
        System.runFinalization()
        Runtime.getRuntime().gc()
        return readRamStatus()
    }
}
