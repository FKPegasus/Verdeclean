package com.example.engine

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import com.example.data.local.CleanerSettings
import com.example.data.local.ExclusionEntity
import com.example.data.model.CandidateAccessBackend
import com.example.data.model.CleanCandidate
import com.example.data.model.ScanCategory
import com.example.data.model.ScanProgressUpdate
import com.example.data.model.StorageNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

data class ScanExecutionResult(
    val candidates: List<CleanCandidate>,
    val storageNodes: List<StorageNode>,
    val scannedFilesCount: Int,
    val scannedTotalBytes: Long,
    val excludedCount: Int
)

data class DeleteExecutionResult(
    val deletedCount: Int,
    val reclaimedBytes: Long,
    val deletedIds: Set<String>
)

class RealScannerEngine(
    private val context: Context,
    private val telemetry: DeviceTelemetry,
    private val maintenance: SystemMaintenanceEngine = SystemMaintenanceEngine(context)
) {
    private val tempExtensions = setOf("tmp", "temp", "bak", "chk", "dmp", "old", "part")
    private val logExtensions = setOf("log")
    private val apkExtensions = setOf("apk", "xapk", "apks", "apkm")
    private val commonFolderNames = setOf(
        "notas", "notes", "photos", "fotos", "videos", "music", "musica",
        "documents", "documentos", "downloads", "descargas", "backups", "respaldos"
    )
    private val packageRegex = Regex("^[a-z][a-z0-9_]*(\\.[a-z0-9_]+){2,}$")

    private val sandboxDir: File
        get() = File(context.filesDir, "verdeclean_sandbox")

    private data class RawScannedFile(
        val id: String,
        val name: String,
        val displayPath: String,
        val sizeBytes: Long,
        val lastModified: Long,
        val uriString: String? = null,
        val filePath: String? = null,
        val isDirectory: Boolean = false,
        val isEmptyDir: Boolean = false,
        val isDemoSandbox: Boolean = false,
        val parentName: String = "",
        val accessBackend: CandidateAccessBackend = CandidateAccessBackend.DIRECT
    )

    suspend fun runFullScan(
        exclusions: List<ExclusionEntity>,
        targetCategories: Set<ScanCategory>? = null,
        settings: CleanerSettings = CleanerSettings(),
        onProgress: (ScanProgressUpdate) -> Unit
    ): ScanExecutionResult = withContext(Dispatchers.IO) {
        val ctx = currentCoroutineContext()
        val categories = targetCategories ?: ScanCategory.entries.toSet()
        val primaryCategory = if (categories.size == 1) categories.first() else ScanCategory.SYSTEM
        val activePatterns = exclusions.filter { it.isEnabled }.map { it.pattern.trim() }.filter { it.isNotEmpty() }

        val shizukuAllowed = ShizukuBridge.isReady() &&
            settings.useShizukuAccess != CleanerSettings.CHOICE_DISABLED
        val rootAllowed = telemetry.isRootVerified() &&
            settings.useRootAccess != CleanerSettings.CHOICE_DISABLED

        val remotePackages = if (shizukuAllowed) {
            ShizukuBridge.listPackages(context, includeSystem = true)
        } else emptyList()

        val installedPackages = if (ScanCategory.CORPSE in categories) {
            telemetry.getInstalledPackageSet(remotePackages)
        } else {
            emptySet()
        }
        val runningPackages = if (!settings.appIncludeRunningApps) {
            telemetry.getRunningPackageNames()
        } else emptySet()
        val systemPackageSet = remotePackages.filter { it.isSystemApp }.mapTo(HashSet()) { it.packageName }

        val rawFilesAll = ArrayList<RawScannedFile>()
        val topNodes = ArrayList<StorageNode>()
        var excludedCount = 0

        fun isExcluded(path: String): Boolean {
            val hit = activePatterns.any { CleanerRules.matchesExclusionPattern(path, it) }
            if (hit) excludedCount++
            return hit
        }

        // 1. Scan app-own real cache directories
        ctx.ensureActive()
        onProgress(
            ScanProgressUpdate(
                category = primaryCategory,
                stageTitle = "Generando rutas de búsqueda",
                detail = "Caché interna de la app",
                progress = 0.14f
            )
        )
        val cacheDirs = listOfNotNull(context.cacheDir, context.externalCacheDir)
        for (dir in cacheDirs) {
            ctx.ensureActive()
            if (dir.exists()) {
                val collected = scanLocalDirectory(dir, dir.name, false, isExcluded = ::isExcluded)
                val totalDirBytes = collected.filter { !it.isDirectory }.sumOf { it.sizeBytes }
                if (totalDirBytes > 0L || collected.isNotEmpty()) {
                    topNodes.add(
                        StorageNode(
                            id = "cache_${dir.absolutePath}",
                            name = if (dir == context.cacheDir) "Caché interna (app)" else "Caché externa (app)",
                            displayPath = dir.absolutePath,
                            sizeBytes = totalDirBytes,
                            isDirectory = true,
                            childCount = collected.size,
                            filePath = dir.absolutePath
                        )
                    )
                }
                rawFilesAll.addAll(collected)
            }
        }

        // 2. Scan sandbox demo directory if user created real test junk
        if (sandboxDir.exists()) {
            ctx.ensureActive()
            onProgress(
                ScanProgressUpdate(
                    category = primaryCategory,
                    stageTitle = "Generando rutas de búsqueda",
                    detail = "Entorno de prueba seguro",
                    progress = 0.28f
                )
            )
            val sandboxCollected = scanLocalDirectory(
                root = sandboxDir,
                rootLabel = "Entorno de prueba",
                isDemo = true,
                isExcluded = ::isExcluded
            )
            val sbBytes = sandboxCollected.filter { !it.isDirectory }.sumOf { it.sizeBytes }
            if (sbBytes > 0L || sandboxCollected.isNotEmpty()) {
                topNodes.add(
                    StorageNode(
                        id = "sandbox_root",
                        name = "Entorno de prueba seguro",
                        displayPath = "app/files/verdeclean_sandbox",
                        sizeBytes = sbBytes,
                        isDirectory = true,
                        childCount = sandboxCollected.size,
                        filePath = sandboxDir.absolutePath
                    )
                )
            }
            rawFilesAll.addAll(sandboxCollected)
        }

        // 3. Scan all user-granted SAF folders
        val safFolders = telemetry.getPersistedSafFolders()
        if (safFolders.isNotEmpty()) {
            val step = 0.30f / safFolders.size
            safFolders.forEachIndexed { idx, folder ->
                ctx.ensureActive()
                onProgress(
                    ScanProgressUpdate(
                        category = primaryCategory,
                        stageTitle = "Explorando almacenamiento",
                        detail = folder.displayName,
                        progress = 0.32f + idx * step
                    )
                )
                val treeUri = Uri.parse(folder.uriString)
                val collected = scanSafTree(treeUri, folder.displayName, ::isExcluded)
                val folderBytes = collected.filter { !it.isDirectory }.sumOf { it.sizeBytes }
                topNodes.add(
                    StorageNode(
                        id = "saf_${folder.uriString}",
                        name = folder.displayName,
                        displayPath = folder.displayName,
                        sizeBytes = folderBytes,
                        isDirectory = true,
                        childCount = collected.size,
                        uri = treeUri,
                        accessBackend = CandidateAccessBackend.SAF
                    )
                )
                rawFilesAll.addAll(collected)
            }
        }

        // 4. Scan Android/data, Android/obb, Android/media via official Shizuku UserService
        if (shizukuAllowed) {
            ctx.ensureActive()
            onProgress(
                ScanProgressUpdate(
                    category = primaryCategory,
                    stageTitle = "Leyendo Android/data con Shizuku",
                    detail = "UserService oficial activo",
                    progress = 0.36f
                )
            )
            val batches = PrivilegedScanner.collectShizukuTargets(context, categories, settings)
            for (batch in batches) {
                val filtered = batch.files.filterNot { isExcluded(it.path) }
                val totalBytes = filtered.filter { !it.isDirectory }.sumOf { it.sizeBytes }
                if (filtered.isNotEmpty()) {
                    topNodes.add(
                        StorageNode(
                            id = "shizuku_root_${batch.rootPath}",
                            name = batch.label,
                            displayPath = batch.rootPath,
                            sizeBytes = totalBytes,
                            isDirectory = true,
                            childCount = filtered.size,
                            filePath = batch.rootPath,
                            accessBackend = CandidateAccessBackend.SHIZUKU
                        )
                    )
                    filtered.forEach { entry ->
                        rawFilesAll.add(
                            RawScannedFile(
                                id = "shizuku_${entry.path}",
                                name = entry.name,
                                displayPath = entry.path,
                                sizeBytes = entry.sizeBytes,
                                lastModified = entry.lastModified,
                                filePath = entry.path,
                                isDirectory = entry.isDirectory,
                                isEmptyDir = entry.isEmptyDir,
                                accessBackend = CandidateAccessBackend.SHIZUKU
                            )
                        )
                    }
                }
            }
        }

        val rawFiles = rawFilesAll.distinctBy { it.id }
        val now = System.currentTimeMillis()
        val candidates = ArrayList<CleanCandidate>()
        val usedCandidateIds = HashSet<String>()
        val minAppAgeMs = settings.appMinAgeHours.coerceAtLeast(0).toLong() * 3_600_000L

        // Phase 1: CORPSE (CorpseFinder) — matches ScanCategory.entries order
        if (ScanCategory.CORPSE in categories) {
            ctx.ensureActive()
            onProgress(
                ScanProgressUpdate(
                    category = ScanCategory.CORPSE,
                    stageTitle = "Buscando residuos huérfanos",
                    detail = "Comparando con apps instaladas",
                    progress = if (categories.size == 1) 0.72f else 0.42f
                )
            )
            for (rf in rawFiles) {
                ctx.ensureActive()
                if (!rf.isDirectory) continue
                val lowerPath = rf.displayPath.lowercase(Locale.ROOT)
                val lowerName = rf.name.lowercase(Locale.ROOT)
                val isObb = lowerPath.contains("/obb/") || lowerPath.contains("android_obb")
                val isPublicData = lowerPath.contains("android/data") || lowerPath.contains("android_data")
                val isMediaDir = lowerPath.contains("android/media") || lowerPath.contains("media/")
                if (isObb && !settings.corpseFilterObbResources) continue
                if (isPublicData && !settings.corpseFilterPublicAppData) continue
                if (isMediaDir && !settings.corpseFilterPublicMedia) continue
                if (!isObb && !isPublicData && !isMediaDir && !settings.corpseFilterSdCard) continue
                if (!settings.corpseIncludeCommonNames && lowerName in commonFolderNames) continue
                if (!settings.corpseIncludeDesirableRemnants &&
                    (lowerPath.contains("dcim") || lowerPath.contains("pictures") || lowerPath.contains("backup") || lowerPath.contains("saves"))
                ) continue
                if (!settings.corpseIncludeDesirableRemnants && CleanerRules.isProtectedSystemPackageName(rf.name)) continue

                if (packageRegex.matches(rf.name) && rf.name !in installedPackages) {
                    if (usedCandidateIds.add(rf.id)) {
                        val folderBytes = computeDescendantSize(rf, rawFiles)
                        candidates.add(
                            CleanCandidate(
                                id = rf.id,
                                name = rf.name,
                                displayPath = rf.displayPath,
                                sizeBytes = folderBytes,
                                category = ScanCategory.CORPSE,
                                reason = "Residuo de app desinstalada",
                                lastModified = rf.lastModified,
                                uriString = rf.uriString,
                                filePath = rf.filePath,
                                isDirectory = true,
                                isDemoSandbox = rf.isDemoSandbox,
                                isSelected = true,
                                subTag = if (rf.accessBackend == CandidateAccessBackend.SHIZUKU) "Shizuku" else null,
                                accessBackend = rf.accessBackend,
                                ownerPackageName = rf.name
                            )
                        )
                    }
                }
            }
        }

        // Phase 2: SYSTEM (App caches, APKs, forgotten downloads, SystemCleaner filters)
        if (ScanCategory.SYSTEM in categories) {
            ctx.ensureActive()
            onProgress(
                ScanProgressUpdate(
                    category = ScanCategory.SYSTEM,
                    stageTitle = "Analizando archivos de sistema",
                    detail = "Caché temporal, APKs y registros",
                    progress = if (categories.size == 1) 0.62f else 0.56f
                )
            )
        }

        // A. App Cache candidates -> internal, external, and Shizuku Android/data/*/cache
        if (ScanCategory.SYSTEM in categories && (settings.appPrivateCaches || settings.appPublicCaches || settings.appHiddenCaches || settings.appIncludeInaccessibleCaches)) {
            val internalCachePath = context.cacheDir.absolutePath
            val externalCachePath = context.externalCacheDir?.absolutePath
            for (rf in rawFiles) {
                ctx.ensureActive()
                val ownerPkg = PrivilegedScanner.extractOwnerPackage(rf.filePath ?: rf.displayPath)
                if (ownerPkg != null && !settings.appIncludeRunningApps && ownerPkg in runningPackages) continue
                if (ownerPkg != null && !settings.appIncludeSystemApps &&
                    (ownerPkg in systemPackageSet || CleanerRules.isProtectedSystemPackageName(ownerPkg))
                ) continue

                val isOwnCache = rf.filePath != null && !rf.isDirectory && isInsideCacheDir(rf.filePath)
                val isShizukuCache = rf.accessBackend == CandidateAccessBackend.SHIZUKU &&
                    PrivilegedScanner.looksLikeShizukuCachePath((rf.filePath ?: rf.displayPath).lowercase(Locale.ROOT)) &&
                    !rf.isDirectory
                if (!isOwnCache && !isShizukuCache) continue

                val isInternal = isOwnCache && rf.filePath!!.startsWith(internalCachePath)
                val isExternal = (isOwnCache && externalCachePath != null && rf.filePath!!.startsWith(externalCachePath)) || isShizukuCache
                val isHidden = rf.name.startsWith(".") || rf.displayPath.contains("/.")
                val allowed = (isInternal && settings.appPrivateCaches) ||
                    (isExternal && (settings.appPublicCaches || (isShizukuCache && settings.appIncludeInaccessibleCaches))) ||
                    (isHidden && settings.appHiddenCaches)
                if (!allowed) continue
                val ageMs = if (rf.lastModified > 0L) (now - rf.lastModified).coerceAtLeast(0L) else Long.MAX_VALUE
                if (rf.sizeBytes < settings.appMinSizeBytes && rf.sizeBytes > 0L) continue
                if (minAppAgeMs > 0L && ageMs < minAppAgeMs) continue
                if (usedCandidateIds.add(rf.id)) {
                    candidates.add(
                        CleanCandidate(
                            id = rf.id,
                            name = rf.name,
                            displayPath = rf.displayPath,
                            sizeBytes = rf.sizeBytes,
                            category = ScanCategory.SYSTEM,
                            reason = when {
                                isShizukuCache -> "Caché de app (Shizuku · ${ownerPkg ?: "Android/data"})"
                                isInternal -> "Caché interna de la app"
                                else -> "Caché temporal de la app"
                            },
                            lastModified = rf.lastModified,
                            filePath = rf.filePath,
                            subTag = if (isShizukuCache) "Shizuku" else "Caché",
                            isSelected = true,
                            accessBackend = rf.accessBackend,
                            ownerPackageName = ownerPkg
                        )
                    )
                }
            }
        }

        // B. Messaging Cleaner & App Media filters run after SYSTEM so caches aren't duplicated
        // (moved cleanly below SYSTEM & DUPLICATE check; we preserve exact ordering below)

        // C. APK / XAPK / Forgotten large Downloads -> grouped under SYSTEM
        if (ScanCategory.SYSTEM in categories) {
            onProgress(
                ScanProgressUpdate(
                    category = ScanCategory.SYSTEM,
                    stageTitle = "Revisando instaladores y descargas",
                    detail = "APKs y archivos olvidados",
                    progress = if (categories.size == 1) 0.78f else 0.62f
                )
            )
            for (rf in rawFiles) {
                ctx.ensureActive()
                if (rf.isDirectory || rf.id in usedCandidateIds) continue
                val lowerPath = rf.displayPath.lowercase(Locale.ROOT)
                val lowerName = rf.name.lowercase(Locale.ROOT)
                val ext = lowerName.substringAfterLast('.', "")
                val ageDays = if (rf.lastModified > 0L) ((now - rf.lastModified) / 86_400_000L).coerceAtLeast(0L) else 0L

                if (ext in apkExtensions && settings.sysObsoleteApks) {
                    val (tag, reason) = inspectApkStatus(rf)
                    if (tag == "Ya instalado" && !settings.sysIncludeSameApkVersion) continue
                    candidates.add(
                        CleanCandidate(
                            id = rf.id,
                            name = rf.name,
                            displayPath = rf.displayPath,
                            sizeBytes = rf.sizeBytes,
                            category = ScanCategory.SYSTEM,
                            reason = reason,
                            lastModified = rf.lastModified,
                            uriString = rf.uriString,
                            filePath = rf.filePath,
                            isDemoSandbox = rf.isDemoSandbox,
                            subTag = tag,
                            isSelected = tag == "Obsoleto" || tag == "Ya instalado"
                        )
                    )
                    usedCandidateIds.add(rf.id)
                } else if ((lowerPath.contains("download") || lowerPath.contains("descargas")) &&
                    ((rf.sizeBytes >= 25L * 1024L * 1024L) || (ageDays >= 14 && rf.sizeBytes >= 500_000L))
                ) {
                    candidates.add(
                        CleanCandidate(
                            id = rf.id,
                            name = rf.name,
                            displayPath = rf.displayPath,
                            sizeBytes = rf.sizeBytes,
                            category = ScanCategory.SYSTEM,
                            reason = if (ageDays >= 14) "Descarga olvidada ($ageDays días)" else "Descarga grande",
                            lastModified = rf.lastModified,
                            uriString = rf.uriString,
                            filePath = rf.filePath,
                            isDemoSandbox = rf.isDemoSandbox,
                            subTag = "Descarga",
                            isSelected = false
                        )
                    )
                    usedCandidateIds.add(rf.id)
                }
            }
        }

        // CorpseFinder already executed in Phase 1 to follow ScanCategory.entries order.

        // E. SystemCleaner: respects every SystemCleaner filter toggle
        if (ScanCategory.SYSTEM in categories) {
            for (rf in rawFiles) {
                ctx.ensureActive()
                if (rf.id in usedCandidateIds) continue
                val lowerName = rf.name.lowercase(Locale.ROOT)
                val lowerPath = rf.displayPath.lowercase(Locale.ROOT)
                val ext = lowerName.substringAfterLast('.', "")
                val reasonTag: String? = when {
                    rf.isDirectory && rf.isEmptyDir && settings.sysEmptyFolders -> "Carpeta vacía"
                    rf.isDirectory && lowerName == "lost.dir" && settings.sysLostDir -> "Carpeta LOST.DIR"
                    rf.isDirectory && (lowerName == ".thumbnails" || lowerName == "thumbnails") &&
                        (settings.sysThumbnails || settings.appMediaThumbnails) -> "Miniaturas en caché"
                    rf.isDirectory && (lowerName == "crashlytics" || lowerName == "analytics") &&
                        (settings.sysAnalyticsFiles || settings.appAnalytics) -> "Datos de análisis"
                    rf.isDirectory && (lowerName == ".trash" || lowerName == "trash") &&
                        (settings.sysTrashFiles || settings.appRecycleBins) -> "Carpeta de papelera"
                    rf.isDirectory && lowerName.startsWith(".trash-") && settings.sysLinuxFiles -> "Papelera Linux"

                    !rf.isDirectory && (ext in logExtensions || lowerName.endsWith(".log.1")) && settings.sysLogFiles ->
                        "Archivo de registro .$ext"
                    !rf.isDirectory && (ext in tempExtensions) && settings.sysTempFiles ->
                        "Archivo temporal .$ext"
                    !rf.isDirectory && (lowerName == ".ds_store" || lowerName.startsWith("._")) && settings.sysMacFiles ->
                        "Metadato de macOS"
                    !rf.isDirectory && (lowerName == "thumbs.db" || lowerName == "desktop.ini") && settings.sysWindowsFiles ->
                        "Archivo del sistema Windows"
                    !rf.isDirectory && (lowerName.endsWith("~") || lowerPath.contains(".trash-")) && settings.sysLinuxFiles ->
                        "Archivo temporal Linux"
                    !rf.isDirectory && (lowerPath.contains(".trash") || lowerName.startsWith(".trashed-")) &&
                        (settings.sysTrashFiles || settings.appRecycleBins) -> "Archivo en papelera"
                    !rf.isDirectory && (lowerPath.contains("/ads/") || lowerPath.contains("adcache") || lowerName.startsWith("ad_")) &&
                        (settings.sysAdFiles || settings.appAdData) -> "Archivo de anuncios"
                    !rf.isDirectory && (lowerPath.contains("analytics") || lowerPath.contains("crashlytics")) &&
                        (settings.sysAnalyticsFiles || settings.appAnalytics) -> "Archivo de análisis"
                    !rf.isDirectory && (lowerPath.contains("bugreport") || lowerPath.contains("error_report") || ext == "dmp") &&
                        settings.appErrorReports -> "Reporte de errores"
                    !rf.isDirectory && lowerPath.contains("webview") && settings.appWebViewFiles -> "Caché WebView"
                    !rf.isDirectory && lowerPath.contains("code_cache") && settings.appCodeCache -> "Caché de código"
                    !rf.isDirectory && lowerPath.contains("offline") && settings.appOfflineCache -> "Caché sin conexión"
                    !rf.isDirectory && lowerPath.contains("shortcut") && settings.appShortcutIcons -> "Ícono de acceso en caché"
                    !rf.isDirectory && (lowerPath.contains("unitycache") || lowerPath.contains("gamecache") || lowerPath.contains("shader_cache") || lowerName.contains("shaders_cache")) && settings.appGameFiles -> "Caché temporal de juego"
                    !rf.isDirectory && rf.sizeBytes == 0L && settings.sysTempFiles -> "Archivo vacío (0 B)"
                    else -> null
                }

                if (reasonTag != null) {
                    val dirBytes = if (rf.isDirectory) {
                        if (rf.isEmptyDir) 0L else computeDescendantSize(rf, rawFiles)
                    } else rf.sizeBytes
                    candidates.add(
                        CleanCandidate(
                            id = rf.id,
                            name = rf.name,
                            displayPath = rf.displayPath,
                            sizeBytes = dirBytes,
                            category = ScanCategory.SYSTEM,
                            reason = reasonTag,
                            lastModified = rf.lastModified,
                            uriString = rf.uriString,
                            filePath = rf.filePath,
                            isDirectory = rf.isDirectory,
                            isDemoSandbox = rf.isDemoSandbox,
                            isSelected = true,
                            accessBackend = rf.accessBackend,
                            ownerPackageName = PrivilegedScanner.extractOwnerPackage(rf.filePath ?: rf.displayPath)
                        )
                    )
                    usedCandidateIds.add(rf.id)
                }
            }
        }

        // E2. Verified Root CorpseFinder & SystemCleaner scans (only when `su -c id` returned uid=0)
        if (rootAllowed && (ScanCategory.CORPSE in categories || ScanCategory.SYSTEM in categories)) {
            ctx.ensureActive()
            onProgress(
                ScanProgressUpdate(
                    category = primaryCategory,
                    stageTitle = "Revisando rutas protegidas (Root)",
                    detail = "ANR, tombstones, /data/data y perfiles ART",
                    progress = 0.68f
                )
            )
            val rootItems = PrivilegedScanner.collectRootSystemCandidates(
                maintenance = maintenance,
                categories = categories,
                settings = settings,
                installedPackages = installedPackages,
                isExcluded = ::isExcluded
            )
            for (item in rootItems) {
                if (usedCandidateIds.add(item.id)) candidates.add(item)
            }
        }

        // Phase 3: DUPLICATE — collision-free group IDs & title normalization via CleanerRules
        if (ScanCategory.DUPLICATE in categories) {
            ctx.ensureActive()
            onProgress(
                ScanProgressUpdate(
                    category = ScanCategory.DUPLICATE,
                    stageTitle = "Comparando títulos duplicados",
                    detail = "Verificando tamaño y huella SHA-256",
                    progress = if (categories.size == 1) 0.65f else 0.72f
                )
            )
            val titleGroups = rawFiles
                .filter { !it.isDirectory && it.sizeBytes > 0L && it.id !in usedCandidateIds }
                .filter {
                    val lower = it.name.lowercase(Locale.ROOT)
                    !lower.contains("msgstore") && !lower.endsWith(".crypt14") && !lower.endsWith(".crypt15")
                }
                .groupBy {
                    if (settings.dupRequireMatchingTitle) CleanerRules.normalizeDuplicateTitle(it.name) to it.sizeBytes
                    else it.sizeBytes.toString() to it.sizeBytes
                }
                .filterValues { it.size > 1 }

            val groupTotal = titleGroups.size.coerceAtLeast(1)
            titleGroups.entries.forEachIndexed { idx, (_, group) ->
                ctx.ensureActive()
                val normalized = CleanerRules.normalizeDuplicateTitle(group.first().name)
                onProgress(
                    ScanProgressUpdate(
                        category = ScanCategory.DUPLICATE,
                        stageTitle = if (settings.dupVerifySha256) "Verificando huella SHA-256" else "Agrupando copias",
                        detail = group.first().name,
                        progress = if (categories.size == 1) {
                            0.65f + (idx.toFloat() / groupTotal.toFloat()) * 0.30f
                        } else {
                            0.72f + (idx.toFloat() / groupTotal.toFloat()) * 0.14f
                        }
                    )
                )
                val hashed = if (settings.dupVerifySha256) {
                    group.mapNotNull { rf ->
                        ctx.ensureActive()
                        val hash = computeSha256(rf)
                        if (hash != null) rf to hash else null
                    }.groupBy({ it.second }, { it.first })
                } else {
                    mapOf("size_${group.first().sizeBytes}" to group)
                }

                for ((hash, dupes) in hashed) {
                    if (dupes.size < 2) continue
                    val sorted = if (settings.dupKeepNewest) dupes.sortedByDescending { it.lastModified }
                    else dupes.sortedBy { it.lastModified }
                    val prefix = hash.take(10)
                    val groupId = CleanerRules.buildDuplicateGroupId(
                        hashOrSizeKey = hash,
                        normalizedTitle = normalized,
                        sizeBytes = group.first().sizeBytes,
                        requireMatchingTitle = settings.dupRequireMatchingTitle
                    )
                    sorted.forEachIndexed { index, rf ->
                        val isOriginal = index == 0
                        if (usedCandidateIds.add(rf.id)) {
                            candidates.add(
                                CleanCandidate(
                                    id = rf.id,
                                    name = rf.name,
                                    displayPath = rf.displayPath,
                                    sizeBytes = rf.sizeBytes,
                                    category = ScanCategory.DUPLICATE,
                                    reason = if (isOriginal) "Original conservado" else if (settings.dupVerifySha256) "Duplicado por título y hash" else "Copia con mismo tamaño",
                                    lastModified = rf.lastModified,
                                    uriString = rf.uriString,
                                    filePath = rf.filePath,
                                    sha256Prefix = if (settings.dupVerifySha256) prefix else null,
                                    duplicateGroupId = groupId,
                                    isOriginalInGroup = isOriginal,
                                    isDemoSandbox = rf.isDemoSandbox,
                                    isSelected = !isOriginal,
                                    accessBackend = rf.accessBackend
                                )
                            )
                        }
                    }
                }
            }

            // Perceptual photo similarity (64-bit dHash, Hamming distance <= 6)
            val candidatePhotos = rawFiles
                .filter {
                    !it.isDirectory && it.id !in usedCandidateIds &&
                        it.accessBackend != CandidateAccessBackend.SHIZUKU &&
                        BlurDetector.isImageFile(it.name) &&
                        it.sizeBytes in 4_000L..18_000_000L
                }
                .take(80)
            if (candidatePhotos.size >= 2) {
                val hashes = candidatePhotos.mapNotNull { rf ->
                    ctx.ensureActive()
                    val h = BlurDetector.computeDHash(context, rf.filePath, rf.uriString)
                    if (h != null) rf to h else null
                }
                val visited = HashSet<String>()
                for (i in hashes.indices) {
                    val (baseFile, baseHash) = hashes[i]
                    if (baseFile.id in visited) continue
                    val cluster = mutableListOf(baseFile)
                    for (j in i + 1 until hashes.size) {
                        val (otherFile, otherHash) = hashes[j]
                        if (otherFile.id in visited) continue
                        if (CleanerRules.hammingDistance64(baseHash, otherHash) <= 6) {
                            cluster.add(otherFile)
                        }
                    }
                    if (cluster.size >= 2) {
                        val sorted = if (settings.dupKeepNewest) cluster.sortedByDescending { it.lastModified }
                        else cluster.sortedBy { it.lastModified }
                        val groupId = "sim_${baseHash.toULong().toString(16)}"
                        sorted.forEachIndexed { idx, rf ->
                            visited.add(rf.id)
                            val isOriginal = idx == 0
                            if (usedCandidateIds.add(rf.id)) {
                                candidates.add(
                                    CleanCandidate(
                                        id = rf.id,
                                        name = rf.name,
                                        displayPath = rf.displayPath,
                                        sizeBytes = rf.sizeBytes,
                                        category = ScanCategory.DUPLICATE,
                                        reason = if (isOriginal) "Original conservado (visual)" else "Foto visualmente similar",
                                        lastModified = rf.lastModified,
                                        uriString = rf.uriString,
                                        filePath = rf.filePath,
                                        duplicateGroupId = groupId,
                                        isOriginalInGroup = isOriginal,
                                        isDemoSandbox = rf.isDemoSandbox,
                                        subTag = "Similar",
                                        isSelected = false,
                                        accessBackend = rf.accessBackend
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Phase 4: MEDIA (Messaging Cleaner + Old Screenshots + Blurry Photos)
        if (ScanCategory.MEDIA in categories) {
            ctx.ensureActive()
            onProgress(
                ScanProgressUpdate(
                    category = ScanCategory.MEDIA,
                    stageTitle = "Buscando en apps de mensajería",
                    detail = "Aplicando filtros de multimedia y caché",
                    progress = if (categories.size == 1) 0.56f else 0.88f
                )
            )
            val waBackups = if (settings.appWhatsAppBackups) {
                rawFiles.filter {
                    !it.isDirectory && it.id !in usedCandidateIds &&
                        (it.name.lowercase(Locale.ROOT).contains("msgstore") ||
                            it.displayPath.lowercase(Locale.ROOT).contains("whatsapp/backups"))
                }
            } else emptyList()
            CleanerRules.selectOldWhatsAppBackups(waBackups) { it.lastModified }.forEach { oldBackup ->
                if (usedCandidateIds.add(oldBackup.id)) {
                    candidates.add(
                        CleanCandidate(
                            id = oldBackup.id,
                            name = oldBackup.name,
                            displayPath = oldBackup.displayPath,
                            sizeBytes = oldBackup.sizeBytes,
                            category = ScanCategory.MEDIA,
                            reason = "Respaldo antiguo de WhatsApp (se conserva el más reciente)",
                            lastModified = oldBackup.lastModified,
                            uriString = oldBackup.uriString,
                            filePath = oldBackup.filePath,
                            isDemoSandbox = oldBackup.isDemoSandbox,
                            subTag = "WhatsApp",
                            isSelected = false
                        )
                    )
                }
            }

            for (rf in rawFiles) {
                ctx.ensureActive()
                if (rf.isDirectory || rf.id in usedCandidateIds) continue
                val ageMs = if (rf.lastModified > 0L) (now - rf.lastModified).coerceAtLeast(0L) else Long.MAX_VALUE
                if (rf.sizeBytes < settings.appMinSizeBytes && rf.sizeBytes > 0L) continue
                if (minAppAgeMs > 0L && ageMs < minAppAgeMs) continue
                val lowerPath = rf.displayPath.lowercase(Locale.ROOT)
                val lowerName = rf.name.lowercase(Locale.ROOT)
                if (lowerName.contains("msgstore") || lowerName.endsWith(".crypt14") || lowerName.endsWith(".crypt15")) {
                    continue
                }
                val messengerMatch = detectMessagingItem(lowerPath, lowerName, rf.lastModified, now, settings)
                if (messengerMatch != null && usedCandidateIds.add(rf.id)) {
                    val (appTag, reason) = messengerMatch
                    candidates.add(
                        CleanCandidate(
                            id = rf.id,
                            name = rf.name,
                            displayPath = rf.displayPath,
                            sizeBytes = rf.sizeBytes,
                            category = ScanCategory.MEDIA,
                            reason = reason,
                            lastModified = rf.lastModified,
                            uriString = rf.uriString,
                            filePath = rf.filePath,
                            isDemoSandbox = rf.isDemoSandbox,
                            subTag = appTag,
                            isSelected = false
                        )
                    )
                }
            }

            onProgress(
                ScanProgressUpdate(
                    category = ScanCategory.MEDIA,
                    stageTitle = "Analizando capturas y nitidez",
                    detail = "Detectando fotos borrosas",
                    progress = if (categories.size == 1) 0.80f else 0.94f
                )
            )
            var blurChecks = 0
            for (rf in rawFiles) {
                ctx.ensureActive()
                if (rf.isDirectory || rf.id in usedCandidateIds) continue
                if (!BlurDetector.isImageFile(rf.name)) continue
                val lowerPath = rf.displayPath.lowercase(Locale.ROOT)
                val lowerName = rf.name.lowercase(Locale.ROOT)
                val ageDays = if (rf.lastModified > 0L) ((now - rf.lastModified) / 86_400_000L).coerceAtLeast(0L) else 0L
                val isScreenshot = lowerPath.contains("screenshot") ||
                    lowerPath.contains("captura") ||
                    lowerName.startsWith("screen_")

                if (settings.sysScreenshots && isScreenshot && rf.lastModified > 0L && ageDays >= settings.sysScreenshotMaxAgeDays.toLong()) {
                    if (usedCandidateIds.add(rf.id)) {
                        candidates.add(
                            CleanCandidate(
                                id = rf.id,
                                name = rf.name,
                                displayPath = rf.displayPath,
                                sizeBytes = rf.sizeBytes,
                                category = ScanCategory.MEDIA,
                                reason = "Captura antigua ($ageDays días)",
                                lastModified = rf.lastModified,
                                uriString = rf.uriString,
                                filePath = rf.filePath,
                                isDemoSandbox = rf.isDemoSandbox,
                                subTag = "Captura",
                                isSelected = false
                            )
                        )
                    }
                } else if (blurChecks < 100 && rf.accessBackend != CandidateAccessBackend.SHIZUKU && rf.sizeBytes in 4_000L..18_000_000L) {
                    blurChecks++
                    val sharpness = BlurDetector.computeSharpness(context, rf.filePath, rf.uriString)
                    if (sharpness != null && sharpness < BlurDetector.DEFAULT_BLUR_THRESHOLD && usedCandidateIds.add(rf.id)) {
                        candidates.add(
                            CleanCandidate(
                                id = rf.id,
                                name = rf.name,
                                displayPath = rf.displayPath,
                                sizeBytes = rf.sizeBytes,
                                category = ScanCategory.MEDIA,
                                reason = "Posible foto borrosa (nitidez ${sharpness.toInt()})",
                                lastModified = rf.lastModified,
                                uriString = rf.uriString,
                                filePath = rf.filePath,
                                isDemoSandbox = rf.isDemoSandbox,
                                subTag = "Borrosa",
                                isSelected = false
                            )
                        )
                    }
                }
            }
        }

        // Large files list for Storage Analyzer
        val largeFiles = rawFiles
            .filter { !it.isDirectory && it.sizeBytes >= 10_240L }
            .sortedByDescending { it.sizeBytes }
            .take(18)
            .map { rf ->
                StorageNode(
                    id = "file_${rf.id}",
                    name = rf.name,
                    displayPath = rf.displayPath,
                    sizeBytes = rf.sizeBytes,
                    isDirectory = false,
                    uri = rf.uriString?.let(Uri::parse),
                    filePath = rf.filePath,
                    accessBackend = rf.accessBackend
                )
            }

        val combinedNodes = (topNodes + largeFiles)
            .distinctBy { it.id }
            .sortedByDescending { it.sizeBytes }
        val totalFiles = rawFiles.count { !it.isDirectory }
        val totalBytes = rawFiles.filter { !it.isDirectory }.sumOf { it.sizeBytes }

        onProgress(
            ScanProgressUpdate(
                category = null,
                stageTitle = "¡Análisis completado!",
                detail = "$totalFiles archivos revisados",
                progress = 1.0f
            )
        )
        ScanExecutionResult(
            candidates = candidates
                .distinctBy { it.id }
                .sortedWith(
                    compareBy<CleanCandidate> { it.category.ordinal }
                        .thenByDescending { it.sizeBytes }
                ),
            storageNodes = combinedNodes,
            scannedFilesCount = totalFiles,
            scannedTotalBytes = totalBytes,
            excludedCount = excludedCount
        )
    }

    private fun detectMessagingItem(
        lowerPath: String,
        lowerName: String,
        lastModified: Long,
        now: Long,
        settings: CleanerSettings
    ): Pair<String, String>? {
        val isSent = lowerPath.contains("sent")
        val appTag = when {
            lowerPath.contains("whatsapp") -> {
                if (isSent && !settings.appWhatsAppSent) return null
                if (!isSent && !settings.appWhatsAppReceived) return null
                "WhatsApp"
            }
            lowerPath.contains("telegram") -> {
                if (!settings.appTelegramMedia) return null
                "Telegram"
            }
            lowerPath.contains("discord") -> {
                if (!settings.appDiscordMedia) return null
                "Discord"
            }
            lowerPath.contains("threema") -> {
                if (!settings.appThreemaMedia) return null
                "Threema"
            }
            lowerPath.contains("wechat") || lowerPath.contains("micromsg") -> {
                if (!settings.appWeChatMedia) return null
                "WeChat"
            }
            lowerPath.contains("viber") -> {
                if (!settings.appViberMedia) return null
                "Viber"
            }
            lowerPath.contains("tencent/mobileqq") || lowerPath.contains("chat qq") -> {
                if (!settings.appQqMedia) return null
                "QQ"
            }
            else -> return null
        }
        val ageDays = ((now - lastModified) / 86_400_000L).coerceAtLeast(0L)
        val ext = lowerName.substringAfterLast('.', "")
        return when {
            lowerPath.contains("sticker") || ext == "tgs" ->
                appTag to "Sticker en caché ($appTag)"
            lowerPath.contains("voice note") || lowerPath.contains("audio") || ext == "opus" ->
                appTag to "Nota de voz ($ageDays días · $appTag)"
            isSent ->
                appTag to "Archivo enviado ($appTag)"
            lowerPath.contains("animated gif") || lowerPath.contains("cache") || lowerPath.contains("video note") ->
                appTag to "Caché multimedia / GIF ($appTag)"
            lowerPath.contains("images") || lowerPath.contains("meme") || lowerPath.contains("media") ->
                appTag to "Archivo multimedia ($appTag)"
            else -> null
        }
    }

    private fun inspectApkStatus(rf: RawScannedFile): Pair<String, String> {
        val lowerName = rf.name.lowercase(Locale.ROOT)
        if (!lowerName.endsWith(".apk")) {
            return "XAPK" to "Instalador de paquete empaquetado"
        }
        val filePath = rf.filePath ?: return "APK" to "Instalador APK en almacenamiento"
        return try {
            val pm = context.packageManager
            val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(filePath, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(filePath, 0)
            } ?: return "APK" to "Instalador APK"

            val pkgName = archiveInfo.packageName
            val installed = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkgName, 0)
                }
            } catch (_: Exception) {
                null
            } ?: return "Sin instalar" to "APK no instalado ($pkgName)"

            val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) archiveInfo.longVersionCode else @Suppress("DEPRECATION") archiveInfo.versionCode.toLong()
            val installedCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) installed.longVersionCode else @Suppress("DEPRECATION") installed.versionCode.toLong()
            when {
                archiveCode < installedCode -> "Obsoleto" to "Versión más vieja que la instalada"
                archiveCode == installedCode -> "Ya instalado" to "Misma versión ya instalada"
                else -> "Más nuevo" to "Actualización disponible para $pkgName"
            }
        } catch (_: Exception) {
            "APK" to "Instalador APK en almacenamiento"
        }
    }

    suspend fun deleteCandidates(
        candidates: List<CleanCandidate>,
        forceStopBeforeClean: Boolean = false,
        shizukuAllowed: Boolean = ShizukuBridge.isReady(),
        rootAllowed: Boolean = telemetry.isRootVerified()
    ): DeleteExecutionResult =
        withContext(Dispatchers.IO) {
            val cr = context.contentResolver
            var deleted = 0
            var reclaimed = 0L
            val deletedIds = HashSet<String>()
            val stoppedPackages = HashSet<String>()

            val ordered = candidates.sortedByDescending { it.displayPath.length }
            for (item in ordered) {
                if (forceStopBeforeClean) {
                    val pkg = item.ownerPackageName ?: PrivilegedScanner.extractOwnerPackage(item.filePath ?: item.displayPath)
                    if (pkg != null && pkg != context.packageName && stoppedPackages.add(pkg)) {
                        if (shizukuAllowed || rootAllowed) {
                            maintenance.forceStopApp(pkg, shizukuConnected = shizukuAllowed, hasRoot = rootAllowed)
                        }
                    }
                }
                val success = when (item.accessBackend) {
                    CandidateAccessBackend.SHIZUKU -> {
                        val path = item.filePath
                        if (path != null && shizukuAllowed) ShizukuBridge.deletePath(context, path) else false
                    }
                    CandidateAccessBackend.ROOT -> {
                        val path = item.filePath
                        if (path != null && rootAllowed) maintenance.deleteRootPath(path) else false
                    }
                    CandidateAccessBackend.SAF -> {
                        item.uriString?.let { uriStr ->
                            runCatching { DocumentsContract.deleteDocument(cr, Uri.parse(uriStr)) }.getOrDefault(false)
                        } ?: false
                    }
                    CandidateAccessBackend.DIRECT -> when {
                        item.filePath != null -> {
                            val file = File(item.filePath)
                            if (!file.exists()) true
                            else if (file.isDirectory) file.deleteRecursively()
                            else file.delete()
                        }
                        item.uriString != null -> {
                            runCatching { DocumentsContract.deleteDocument(cr, Uri.parse(item.uriString)) }.getOrDefault(false)
                        }
                        else -> false
                    }
                }
                if (success) {
                    deleted++
                    reclaimed += item.sizeBytes
                    deletedIds.add(item.id)
                }
            }
            DeleteExecutionResult(
                deletedCount = deleted,
                reclaimedBytes = reclaimed,
                deletedIds = deletedIds
            )
        }

    suspend fun deleteStorageNode(node: StorageNode): Boolean = withContext(Dispatchers.IO) {
        when (node.accessBackend) {
            CandidateAccessBackend.SHIZUKU -> node.filePath?.let { ShizukuBridge.deletePath(context, it) } ?: false
            CandidateAccessBackend.ROOT -> node.filePath?.let { maintenance.deleteRootPath(it) } ?: false
            CandidateAccessBackend.SAF -> node.uri?.let {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, it) }.getOrDefault(false)
            } ?: false
            CandidateAccessBackend.DIRECT -> node.filePath?.let { path ->
                if (!CleanerRules.isSafeDeletablePath(path)) return@withContext false
                val f = File(path)
                if (!f.exists()) true else if (f.isDirectory) f.deleteRecursively() else f.delete()
            } ?: false
        }
    }

    suspend fun createSafeDemoWorkspace(): Int = withContext(Dispatchers.IO) {
        val root = sandboxDir
        root.mkdirs()
        val now = System.currentTimeMillis()
        val day = 86_400_000L

        // 1. Simulated residual app folder (CorpseFinder)
        val orphanDir = File(root, "Android_data/com.ejemplo.juegodesinstalado")
        orphanDir.mkdirs()
        File(orphanDir, "shaders_cache.bin").writeBytes(ByteArray(420_000) { (it % 127).toByte() })
        File(orphanDir, "assets_old.dat").writeBytes(ByteArray(680_000) { ((it * 3) % 127).toByte() })

        // 2. SystemCleaner junk files & empty dir
        val logsDir = File(root, "Logs")
        logsDir.mkdirs()
        File(logsDir, "crash_report_2026.log").writeBytes(ByteArray(145_000) { 'L'.code.toByte() })
        File(logsDir, "export_incomplete.tmp").writeBytes(ByteArray(290_000) { 'T'.code.toByte() })
        File(logsDir, "backup_old.bak").writeBytes(ByteArray(180_000) { 'B'.code.toByte() })
        File(root, "Carpeta_Vacia").mkdirs()

        // 3. Messaging Cleaner (WhatsApp / Telegram / Discord)
        val waVoice = File(root, "WhatsApp/Media/WhatsApp Voice Notes")
        waVoice.mkdirs()
        File(waVoice, "PTT-20261001-WA0012.opus").apply {
            writeBytes(ByteArray(310_000) { 'V'.code.toByte() })
            setLastModified(now - day * 45)
        }
        val waStickers = File(root, "WhatsApp/Media/WhatsApp Stickers")
        waStickers.mkdirs()
        File(waStickers, "STK-meme-2026.webp").writeBytes(ByteArray(125_000) { 'S'.code.toByte() })
        val tgCache = File(root, "Telegram/Telegram Cache")
        tgCache.mkdirs()
        File(tgCache, "video_meme_cache.mp4").writeBytes(ByteArray(540_000) { 'M'.code.toByte() })
        val discordCache = File(root, "Discord/Cache")
        discordCache.mkdirs()
        File(discordCache, "gif_reaction_temp.gif").writeBytes(ByteArray(260_000) { 'G'.code.toByte() })

        // 4. Old Screenshot & Real Blurry Photo (smooth gradient -> low Laplacian variance!)
        val shotsDir = File(root, "Pictures/Screenshots")
        shotsDir.mkdirs()
        val shotFile = File(shotsDir, "Screenshot_20261102_comprobante.png")
        writeSmoothPng(shotFile, 320, 320)
        shotFile.setLastModified(now - day * 22)

        val blurryDir = File(root, "DCIM/PruebaFotos")
        blurryDir.mkdirs()
        val blurryFile = File(blurryDir, "foto_movida_borrosa.png")
        writeSmoothPng(blurryFile, 280, 280)

        // 5. Real SHA-256 identical duplicate PDFs
        val docsDir = File(root, "Descargas")
        docsDir.mkdirs()
        val duplicatePayload = ByteArray(512_000) { idx -> ((idx * 17 + 13) % 251).toByte() }
        File(docsDir, "manual_dispositivo.pdf").apply {
            writeBytes(duplicatePayload)
            setLastModified(now - day * 5)
        }
        File(docsDir, "manual_dispositivo (1).pdf").apply {
            writeBytes(duplicatePayload)
            setLastModified(now - day * 2)
        }
        // Forgotten large download (>14 days old)
        File(docsDir, "archivo_grande_viejo.zip").apply {
            writeBytes(ByteArray(920_000) { (it % 200).toByte() })
            setLastModified(now - day * 30)
        }
        // Fake-extension APK installer demo (safe non-executable file)
        File(docsDir, "app_instalador_viejo.xapk").apply {
            writeBytes(ByteArray(640_000) { 'X'.code.toByte() })
            setLastModified(now - day * 18)
        }

        // 6. Real app cache file
        File(context.cacheDir, "thumbs_preview_cache.tmp").writeBytes(ByteArray(160_000) { 'C'.code.toByte() })

        14
    }

    private fun writeSmoothPng(target: File, w: Int, h: Int) {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                Color.rgb(60, 145, 110),
                Color.rgb(175, 225, 200),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        FileOutputStream(target).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
        }
        bmp.recycle()
    }

    fun hasDemoWorkspace(): Boolean = sandboxDir.exists() && (sandboxDir.listFiles()?.isNotEmpty() == true)

    private fun scanLocalDirectory(
        root: File,
        rootLabel: String,
        isDemo: Boolean,
        isExcluded: (String) -> Boolean,
        maxDepth: Int = 8
    ): List<RawScannedFile> {
        val result = ArrayList<RawScannedFile>()
        fun walk(dir: File, relPath: String, depth: Int) {
            if (depth > maxDepth) return
            val children = dir.listFiles() ?: return
            for (child in children) {
                val childRel = "$relPath/${child.name}"
                if (isExcluded(childRel) || isExcluded(child.absolutePath)) continue
                if (child.isDirectory) {
                    val isEmpty = child.listFiles().isNullOrEmpty()
                    result.add(
                        RawScannedFile(
                            id = "file_${child.absolutePath}",
                            name = child.name,
                            displayPath = childRel,
                            sizeBytes = 0L,
                            lastModified = child.lastModified(),
                            filePath = child.absolutePath,
                            isDirectory = true,
                            isEmptyDir = isEmpty,
                            isDemoSandbox = isDemo,
                            parentName = dir.name,
                            accessBackend = CandidateAccessBackend.DIRECT
                        )
                    )
                    walk(child, childRel, depth + 1)
                } else {
                    result.add(
                        RawScannedFile(
                            id = "file_${child.absolutePath}",
                            name = child.name,
                            displayPath = childRel,
                            sizeBytes = child.length(),
                            lastModified = child.lastModified(),
                            filePath = child.absolutePath,
                            isDirectory = false,
                            isDemoSandbox = isDemo,
                            parentName = dir.name,
                            accessBackend = CandidateAccessBackend.DIRECT
                        )
                    )
                }
            }
        }
        walk(root, rootLabel, 0)
        return result
    }

    private fun scanSafTree(
        treeUri: Uri,
        rootLabel: String,
        isExcluded: (String) -> Boolean,
        maxEntries: Int = 3000,
        maxDepth: Int = 8
    ): List<RawScannedFile> {
        val cr = context.contentResolver
        val result = ArrayList<RawScannedFile>()
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        fun walk(parentDocId: String, relPath: String, depth: Int) {
            if (depth > maxDepth || result.size >= maxEntries) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val subDirs = ArrayList<Pair<String, String>>()
            try {
                cr.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext() && result.size < maxEntries) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val name = cursor.getString(nameIdx) ?: "sin_nombre"
                        val mime = cursor.getString(mimeIdx) ?: ""
                        val size = if (cursor.isNull(sizeIdx)) 0L else cursor.getLong(sizeIdx)
                        val modified = if (cursor.isNull(modIdx)) 0L else cursor.getLong(modIdx)
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val childRel = "$relPath/$name"
                        if (isExcluded(childRel)) continue

                        val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                        if (isDir) {
                            result.add(
                                RawScannedFile(
                                    id = "saf_$docUri",
                                    name = name,
                                    displayPath = childRel,
                                    sizeBytes = 0L,
                                    lastModified = modified,
                                    uriString = docUri.toString(),
                                    isDirectory = true,
                                    isEmptyDir = false,
                                    accessBackend = CandidateAccessBackend.SAF
                                )
                            )
                            subDirs.add(docId to childRel)
                        } else {
                            result.add(
                                RawScannedFile(
                                    id = "saf_$docUri",
                                    name = name,
                                    displayPath = childRel,
                                    sizeBytes = size,
                                    lastModified = modified,
                                    uriString = docUri.toString(),
                                    isDirectory = false,
                                    accessBackend = CandidateAccessBackend.SAF
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Skip unreadable folders gracefully
            }
            for ((subDocId, subRel) in subDirs) {
                walk(subDocId, subRel, depth + 1)
            }
        }

        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return result
        walk(rootDocId, rootLabel, 0)
        return result
    }

    private fun computeDescendantSize(dir: RawScannedFile, all: List<RawScannedFile>): Long {
        val prefix = "${dir.displayPath}/"
        return all.asSequence()
            .filter { !it.isDirectory && it.displayPath.startsWith(prefix) }
            .sumOf { it.sizeBytes }
    }

    private fun isInsideCacheDir(path: String): Boolean {
        val internal = context.cacheDir.absolutePath
        val external = context.externalCacheDir?.absolutePath
        return path.startsWith(internal) || (external != null && path.startsWith(external))
    }

    private fun normalizeDuplicateTitle(name: String): String = CleanerRules.normalizeDuplicateTitle(name)

    private fun computeSha256(rf: RawScannedFile): String? {
        return try {
            val stream: InputStream? = when {
                rf.filePath != null -> File(rf.filePath).takeIf { it.exists() && it.canRead() }?.inputStream()
                rf.uriString != null -> context.contentResolver.openInputStream(Uri.parse(rf.uriString))
                else -> null
            }
            stream?.use { input ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(16 * 1024)
                var read: Int
                var totalRead = 0L
                val maxHashBytes = 20L * 1024L * 1024L
                while (input.read(buffer).also { read = it } != -1 && totalRead < maxHashBytes) {
                    digest.update(buffer, 0, read)
                    totalRead += read
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        } catch (_: Exception) {
            null
        }
    }
}
