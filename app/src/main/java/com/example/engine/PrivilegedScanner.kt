package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.data.local.CleanerSettings
import com.example.data.model.CandidateAccessBackend
import com.example.data.model.CleanCandidate
import com.example.data.model.ScanCategory
import com.example.data.model.StorageNode
import java.io.File
import java.util.Locale

data class PrivilegedScanBatch(
    val files: List<RemoteDirEntry>,
    val backend: CandidateAccessBackend,
    val label: String,
    val rootPath: String
)

/**
 * Escaneo y exploración privilegiada real usando el UserService oficial de Shizuku
 * y (solo cuando el usuario ha verificado Root real) rutas protegidas con `su -c`.
 */
object PrivilegedScanner {
    private val packageFromDataRegex = Regex("""/(?:Android/(?:data|obb|media)|data/data|data/user/\d+)/([a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z0-9_]+)+)(?:/|$)""")

    fun extractOwnerPackage(path: String?): String? {
        if (path.isNullOrBlank()) return null
        return packageFromDataRegex.find(path)?.groupValues?.getOrNull(1)
    }

    suspend fun collectShizukuTargets(
        context: Context,
        categories: Set<ScanCategory>,
        settings: CleanerSettings
    ): List<PrivilegedScanBatch> {
        val batches = ArrayList<PrivilegedScanBatch>()
        val targets = linkedMapOf<String, String>()
        if (ScanCategory.CORPSE in categories || ScanCategory.SYSTEM in categories) {
            if (settings.corpseFilterPublicAppData || settings.appPublicCaches || settings.appHiddenCaches || settings.appIncludeInaccessibleCaches) {
                targets["/storage/emulated/0/Android/data"] = "Android/data (Shizuku)"
            }
            if (settings.corpseFilterObbResources || settings.appGameFiles) {
                targets["/storage/emulated/0/Android/obb"] = "Android/obb (Shizuku)"
            }
        }
        if (ScanCategory.CORPSE in categories || ScanCategory.MEDIA in categories) {
            if (settings.corpseFilterPublicMedia ||
                settings.appWhatsAppReceived || settings.appWhatsAppSent ||
                settings.appWhatsAppBackups || settings.appTelegramMedia || settings.appDiscordMedia
            ) {
                targets["/storage/emulated/0/Android/media"] = "Android/media (Shizuku)"
            }
        }
        for ((path, label) in targets) {
            val entries = ShizukuBridge.listDirectory(context, path, maxEntries = 1800, maxDepth = 4)
            if (entries.isNotEmpty()) {
                batches.add(PrivilegedScanBatch(entries, CandidateAccessBackend.SHIZUKU, label, path))
            }
        }
        return batches
    }

    suspend fun collectRootSystemCandidates(
        maintenance: SystemMaintenanceEngine,
        categories: Set<ScanCategory>,
        settings: CleanerSettings,
        installedPackages: Set<String>,
        isExcluded: (String) -> Boolean
    ): List<CleanCandidate> {
        val out = ArrayList<CleanCandidate>()
        val packageRegex = Regex("^[a-z][a-z0-9_]*(\\.[a-z0-9_]+){2,}$")

        if (ScanCategory.CORPSE in categories) {
            val corpseRoots = mutableListOf<Triple<String, Boolean, String>>()
            corpseRoots.add(Triple("/data/data", settings.corpseFilterPrivateAppData, "Datos privados de app eliminada (Root)"))
            corpseRoots.add(Triple("/data/dalvik-cache", settings.corpseFilterDalvikCache, "Caché Dalvik huérfana (Root)"))
            corpseRoots.add(Triple("/data/misc/profiles/cur/0", settings.corpseFilterArtProfiles, "Perfil ART residual (Root)"))
            corpseRoots.add(Triple("/data/misc/profiles/ref", settings.corpseFilterArtProfiles, "Perfil ART de referencia (Root)"))
            corpseRoots.add(Triple("/data/app", settings.corpseFilterAppLibraries || settings.corpseFilterAppSources, "Resto de librería/APK (Root)"))
            corpseRoots.add(Triple("/data/app-private", settings.corpseFilterPrivateAppSources, "APK privado huérfano (Root)"))
            corpseRoots.add(Triple("/data/app-asec", settings.corpseFilterEncryptedAppResources, "Recurso cifrado huérfano (Root)"))

            for ((dir, enabled, reason) in corpseRoots) {
                if (!enabled) continue
                val entries = maintenance.listRootDirectory(dir, maxEntries = 300, maxDepth = 1)
                for (entry in entries) {
                    if (isExcluded(entry.path)) continue
                    val candidatePkg = entry.name.substringBefore('-').substringBefore('@')
                    if (!packageRegex.matches(candidatePkg)) continue
                    if (candidatePkg in installedPackages) continue
                    if (!settings.corpseIncludeDesirableRemnants && CleanerRules.isProtectedSystemPackageName(candidatePkg)) continue
                    out.add(
                        CleanCandidate(
                            id = "root_corpse_${entry.path}",
                            name = entry.name,
                            displayPath = entry.path,
                            sizeBytes = entry.sizeBytes,
                            category = ScanCategory.CORPSE,
                            reason = reason,
                            lastModified = entry.lastModified,
                            filePath = entry.path,
                            isDirectory = entry.isDirectory,
                            subTag = "Root",
                            isSelected = false,
                            accessBackend = CandidateAccessBackend.ROOT,
                            ownerPackageName = candidatePkg
                        )
                    )
                }
            }
        }

        if (ScanCategory.SYSTEM in categories) {
            val sysRoots = listOf(
                Triple("/data/anr", settings.sysAnrErrors, "Registro de error ANR (Root)"),
                Triple("/data/local/tmp", settings.sysLocalTemp, "Temporal local /data/local/tmp (Root)"),
                Triple("/cache", settings.sysDownloadCache, "Caché de descargas del sistema (Root)"),
                Triple("/data/system/dropbox", settings.sysDropboxLogs, "Registro Dropbox del sistema (Root)"),
                Triple("/data/system_ce/0/recent_tasks", settings.sysRecentTasks, "Tareas recientes del sistema (Root)"),
                Triple("/data/tombstones", settings.sysCrashTombstones, "Volcado Tombstone (Root)"),
                Triple("/data/system/usagestats", settings.sysUsageStats, "Estadísticas de uso (Root)"),
                Triple("/data/app", settings.sysInstallerCache, "Caché del instalador (Root)")
            )
            for ((dir, enabled, reason) in sysRoots) {
                if (!enabled) continue
                val entries = maintenance.listRootDirectory(dir, maxEntries = 250, maxDepth = 2)
                for (entry in entries) {
                    if (isExcluded(entry.path)) continue
                    if (dir == "/data/app" && !entry.name.endsWith(".tmp") && !entry.name.contains("vmdl")) continue
                    out.add(
                        CleanCandidate(
                            id = "root_sys_${entry.path}",
                            name = entry.name,
                            displayPath = entry.path,
                            sizeBytes = entry.sizeBytes,
                            category = ScanCategory.SYSTEM,
                            reason = reason,
                            lastModified = entry.lastModified,
                            filePath = entry.path,
                            isDirectory = entry.isDirectory,
                            subTag = "Root",
                            isSelected = false,
                            accessBackend = CandidateAccessBackend.ROOT
                        )
                    )
                }
            }

            if (settings.appIncludeOtherUsers) {
                val users = maintenance.listRootDirectory("/data/user", maxEntries = 20, maxDepth = 0)
                for (u in users) {
                    if (u.name == "0" || !u.name.all { it.isDigit() }) continue
                    val pkgDirs = maintenance.listRootDirectory("${u.path}", maxEntries = 250, maxDepth = 0)
                    for (pkgDir in pkgDirs) {
                        val cachePath = "${pkgDir.path}/cache"
                        if (isExcluded(cachePath)) continue
                        out.add(
                            CleanCandidate(
                                id = "root_usercache_$cachePath",
                                name = "cache (${pkgDir.name})",
                                displayPath = cachePath,
                                sizeBytes = pkgDir.sizeBytes,
                                category = ScanCategory.SYSTEM,
                                reason = "Caché de otro usuario (${u.name})",
                                lastModified = pkgDir.lastModified,
                                filePath = cachePath,
                                isDirectory = true,
                                subTag = "Multi-usuario",
                                isSelected = false,
                                accessBackend = CandidateAccessBackend.ROOT,
                                ownerPackageName = pkgDir.name
                            )
                        )
                    }
                }
            }
        }
        return out
    }

    /**
     * Lista los hijos directos de un nodo del Analizador de Almacenamiento para navegación jerárquica real.
     */
    suspend fun browseChildren(
        context: Context,
        node: StorageNode,
        maintenance: SystemMaintenanceEngine
    ): List<StorageNode> {
        if (!node.isDirectory) return emptyList()
        return when (node.accessBackend) {
            CandidateAccessBackend.SHIZUKU -> {
                val path = node.filePath ?: return emptyList()
                ShizukuBridge.listDirectory(context, path, maxEntries = 250, maxDepth = 0)
                    .map { entry ->
                        StorageNode(
                            id = "shizuku_${entry.path}",
                            name = entry.name,
                            displayPath = entry.path,
                            sizeBytes = entry.sizeBytes,
                            isDirectory = entry.isDirectory,
                            uri = null,
                            filePath = entry.path,
                            accessBackend = CandidateAccessBackend.SHIZUKU
                        )
                    }
                    .sortedWith(compareByDescending<StorageNode> { it.isDirectory }.thenByDescending { it.sizeBytes })
            }
            CandidateAccessBackend.ROOT -> {
                val path = node.filePath ?: return emptyList()
                maintenance.listRootDirectory(path, maxEntries = 250, maxDepth = 0)
                    .map { entry ->
                        StorageNode(
                            id = "root_${entry.path}",
                            name = entry.name,
                            displayPath = entry.path,
                            sizeBytes = entry.sizeBytes,
                            isDirectory = entry.isDirectory,
                            filePath = entry.path,
                            accessBackend = CandidateAccessBackend.ROOT
                        )
                    }
                    .sortedWith(compareByDescending<StorageNode> { it.isDirectory }.thenByDescending { it.sizeBytes })
            }
            CandidateAccessBackend.SAF -> {
                val docUri = node.uri ?: return emptyList()
                val cr = context.contentResolver
                val result = ArrayList<StorageNode>()
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                )
                runCatching {
                    val parentDocId = if (DocumentsContract.isTreeUri(docUri) && !DocumentsContract.isDocumentUri(context, docUri)) {
                        DocumentsContract.getTreeDocumentId(docUri)
                    } else {
                        DocumentsContract.getDocumentId(docUri)
                    }
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(docUri, parentDocId)
                    cr.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                        while (cursor.moveToNext() && result.size < 300) {
                            val id = cursor.getString(idIdx) ?: continue
                            val name = cursor.getString(nameIdx) ?: "sin_nombre"
                            val mime = cursor.getString(mimeIdx) ?: ""
                            val size = if (cursor.isNull(sizeIdx)) 0L else cursor.getLong(sizeIdx)
                            val childUri = DocumentsContract.buildDocumentUriUsingTree(docUri, id)
                            val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                            result.add(
                                StorageNode(
                                    id = "saf_$childUri",
                                    name = name,
                                    displayPath = "${node.displayPath.trimEnd('/')}/$name",
                                    sizeBytes = size,
                                    isDirectory = isDir,
                                    uri = childUri,
                                    accessBackend = CandidateAccessBackend.SAF
                                )
                            )
                        }
                    }
                }
                result.sortedWith(compareByDescending<StorageNode> { it.isDirectory }.thenByDescending { it.sizeBytes })
            }
            CandidateAccessBackend.DIRECT -> {
                val dir = node.filePath?.let { File(it) } ?: return emptyList()
                val children = runCatching { dir.listFiles() }.getOrNull() ?: return emptyList()
                children.map { child ->
                    val size = if (child.isDirectory) {
                        runCatching { computeLocalDirSize(child, maxDepth = 2) }.getOrDefault(0L)
                    } else child.length()
                    StorageNode(
                        id = "file_${child.absolutePath}",
                        name = child.name,
                        displayPath = "${node.displayPath.trimEnd('/')}/${child.name}",
                        sizeBytes = size,
                        isDirectory = child.isDirectory,
                        childCount = if (child.isDirectory) (runCatching { child.listFiles()?.size ?: 0 }.getOrDefault(0)) else 0,
                        filePath = child.absolutePath,
                        accessBackend = CandidateAccessBackend.DIRECT
                    )
                }.sortedWith(compareByDescending<StorageNode> { it.isDirectory }.thenByDescending { it.sizeBytes })
            }
        }
    }

    private fun computeLocalDirSize(dir: File, maxDepth: Int): Long {
        if (maxDepth < 0) return 0L
        var total = 0L
        val children = dir.listFiles() ?: return 0L
        for (child in children) {
            total += if (child.isDirectory) computeLocalDirSize(child, maxDepth - 1) else child.length()
        }
        return total
    }

    fun looksLikeShizukuCachePath(lowerPath: String): Boolean {
        return lowerPath.contains("/cache/") ||
            lowerPath.endsWith("/cache") ||
            lowerPath.contains("/code_cache/") ||
            lowerPath.contains("/.cache/")
    }
}
