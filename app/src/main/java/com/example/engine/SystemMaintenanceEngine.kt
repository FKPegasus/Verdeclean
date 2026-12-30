package com.example.engine

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.local.VerdeDatabase
import com.example.data.model.AutoStartWakeApp
import com.example.data.model.CommandExecutionLog
import com.example.data.model.DbVacuumResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class SystemMaintenanceEngine(private val context: Context) {

    /**
     * Comprueba de forma real si Magisk / KernelSU / APatch concede UID 0 al ejecutar `su -c id`.
     */
    suspend fun verifyRootAccess(): ShizukuShellResult = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(4500L, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@withContext ShizukuShellResult(false, "Tiempo agotado esperando confirmación de su.")
            }
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText().trim() }
            val code = process.exitValue()
            val isUidZero = code == 0 && output.contains("uid=0")
            ShizukuShellResult(
                success = isUidZero,
                output = if (isUidZero) "Root real verificado ($output)" else output.ifBlank { "Permiso root denegado (código $code)" },
                exitCode = code
            )
        } catch (e: Exception) {
            ShizukuShellResult(
                success = false,
                output = "No se pudo invocar su: ${e.message ?: "sin acceso root"}"
            )
        }
    }

    suspend fun runRootShell(command: String, timeoutMs: Long = 8000L): ShizukuShellResult =
        withContext(Dispatchers.IO) {
            try {
                val process = ProcessBuilder("su", "-c", command)
                    .redirectErrorStream(true)
                    .start()
                val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    return@withContext ShizukuShellResult(false, "Tiempo agotado al ejecutar con Root.")
                }
                val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText().trim() }
                val code = process.exitValue()
                ShizukuShellResult(
                    success = code == 0,
                    output = if (out.isNotEmpty()) "$out\n(Código de salida: $code)" else "Completado con código $code.",
                    exitCode = code
                )
            } catch (e: Exception) {
                ShizukuShellResult(
                    success = false,
                    output = "Error al ejecutar con Root: ${e.message ?: "Permiso denegado"}"
                )
            }
        }

    suspend fun listRootDirectory(
        path: String,
        maxEntries: Int = 800,
        maxDepth: Int = 3
    ): List<RemoteDirEntry> = withContext(Dispatchers.IO) {
        val quoted = "'${path.replace("'", "'\"'\"'")}'"
        val cmd = "find $quoted -maxdepth ${maxDepth + 1} -mindepth 1 -printf '%y|%s|%T@|%p\\n' 2>/dev/null | head -n $maxEntries"
        val res = runRootShell(cmd, timeoutMs = 6000L)
        val raw = res.output.substringBeforeLast("\n(Código de salida:").trim()
        if (raw.isEmpty() || raw.startsWith("Completado con código")) return@withContext emptyList()
        val entries = ArrayList<RemoteDirEntry>()
        for (line in raw.lineSequence()) {
            val parts = line.split('|', limit = 4)
            if (parts.size < 4) continue
            val type = parts[0]
            val size = parts[1].toLongOrNull() ?: 0L
            val modSec = parts[2].substringBefore('.').toLongOrNull() ?: 0L
            val p = parts[3]
            val name = p.substringAfterLast('/')
            if (name.isEmpty()) continue
            entries.add(
                RemoteDirEntry(
                    path = p,
                    name = name,
                    isDirectory = type == "d",
                    isEmptyDir = false,
                    sizeBytes = if (type == "d") 0L else size,
                    lastModified = modSec * 1000L
                )
            )
        }
        entries
    }

    suspend fun deleteRootPath(path: String): Boolean = withContext(Dispatchers.IO) {
        if (!CleanerRules.isSafeDeletablePath(path)) return@withContext false
        val quoted = "'${path.replace("'", "'\"'\"'")}'"
        val res = runRootShell("rm -rf -- $quoted", timeoutMs = 6000L)
        res.success
    }

    suspend fun runPrivilegedCommand(
        title: String,
        command: String,
        shizukuConnected: Boolean,
        hasRoot: Boolean
    ): CommandExecutionLog = withContext(Dispatchers.IO) {
        if (shizukuConnected) {
            val res = ShizukuBridge.runCommand(context, command)
            return@withContext CommandExecutionLog(
                title = "$title · Shizuku",
                command = command,
                output = res.output,
                executedDirectly = res.success
            )
        }
        if (hasRoot) {
            val res = runRootShell(command, timeoutMs = 20_000L)
            return@withContext CommandExecutionLog(
                title = "$title · Root",
                command = command,
                output = res.output,
                executedDirectly = res.success
            )
        }
        CommandExecutionLog(
            title = title,
            command = command,
            output = "Conecta Shizuku (UserService oficial) o verifica acceso Root para ejecutar esta acción directamente con un solo toque.",
            executedDirectly = false
        )
    }

    suspend fun trimAllAppCaches(
        shizukuConnected: Boolean,
        hasRoot: Boolean
    ): CommandExecutionLog = withContext(Dispatchers.IO) {
        val cmd = "pm trim-caches 999999999999"
        if (shizukuConnected) {
            val res = ShizukuBridge.trimCaches(context)
            return@withContext CommandExecutionLog(
                title = "Limpiar cachés de apps · Shizuku",
                command = cmd,
                output = res.output,
                executedDirectly = res.success
            )
        }
        if (hasRoot) {
            val res = runRootShell(cmd, timeoutMs = 20_000L)
            return@withContext CommandExecutionLog(
                title = "Limpiar cachés de apps · Root",
                command = cmd,
                output = res.output,
                executedDirectly = res.success
            )
        }
        CommandExecutionLog(
            title = "Limpiar cachés de apps",
            command = cmd,
            output = "Conecta Shizuku o verifica Root para liberar la caché de todas las apps sin borrar tus datos.",
            executedDirectly = false
        )
    }

    suspend fun forceStopApp(
        packageName: String,
        shizukuConnected: Boolean,
        hasRoot: Boolean
    ): CommandExecutionLog = withContext(Dispatchers.IO) {
        if (!CleanerRules.isValidPackageName(packageName)) {
            return@withContext CommandExecutionLog("Forzar detención", "am force-stop", "Nombre de paquete inválido.", false)
        }
        val cmd = "am force-stop $packageName"
        if (shizukuConnected) {
            val res = ShizukuBridge.forceStopPackage(context, packageName)
            return@withContext CommandExecutionLog("Forzar detención · Shizuku", cmd, res.output, res.success)
        }
        if (hasRoot) {
            val res = runRootShell(cmd)
            return@withContext CommandExecutionLog("Forzar detención · Root", cmd, res.output, res.success)
        }
        CommandExecutionLog("Forzar detención", cmd, "Requiere Shizuku o Root conectado.", false)
    }

    suspend fun setAppDisabled(
        packageName: String,
        disabled: Boolean,
        shizukuConnected: Boolean,
        hasRoot: Boolean
    ): CommandExecutionLog = withContext(Dispatchers.IO) {
        if (!CleanerRules.isValidPackageName(packageName)) {
            return@withContext CommandExecutionLog("Congelar app", "pm disable-user", "Nombre de paquete inválido.", false)
        }
        val verb = if (disabled) "Congelar" else "Habilitar"
        val cmd = if (disabled) "pm disable-user --user 0 $packageName" else "pm enable $packageName"
        if (shizukuConnected) {
            val res = ShizukuBridge.setAppDisabled(context, packageName, disabled)
            return@withContext CommandExecutionLog("$verb app · Shizuku", cmd, res.output, res.success)
        }
        if (hasRoot) {
            val res = runRootShell(cmd)
            return@withContext CommandExecutionLog("$verb app · Root", cmd, res.output, res.success)
        }
        CommandExecutionLog("$verb app", cmd, "Requiere Shizuku o Root conectado.", false)
    }

    suspend fun vacuumLocalDatabase(): DbVacuumResult = withContext(Dispatchers.IO) {
        val dbFile: File = context.getDatabasePath("verdeclean_local.db")
        val sizeBefore = if (dbFile.exists()) dbFile.length() else 0L
        val roomDb = VerdeDatabase.getInstance(context)
        val sqlDb = roomDb.openHelper.writableDatabase

        val freeBefore = readPragmaLong(sqlDb, "PRAGMA freelist_count;")
        sqlDb.execSQL("VACUUM;")
        val freeAfter = readPragmaLong(sqlDb, "PRAGMA freelist_count;")
        val sizeAfter = if (dbFile.exists()) dbFile.length() else sizeBefore

        DbVacuumResult(
            sizeBeforeBytes = sizeBefore,
            sizeAfterBytes = sizeAfter,
            freelistPagesBefore = freeBefore,
            freelistPagesAfter = freeAfter
        )
    }

    private fun readPragmaLong(db: androidx.sqlite.db.SupportSQLiteDatabase, query: String): Long {
        return try {
            db.query(query).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
        } catch (_: Exception) {
            0L
        }
    }

    suspend fun inspectAutoStartAndWakeLocks(remotePackages: List<RemotePackageEntry> = emptyList()): List<AutoStartWakeApp> =
        withContext(Dispatchers.IO) {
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
            val seen = HashSet<String>()
            val allPackages = ArrayList<String>(resolved.size + remotePackages.size)
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (seen.add(pkg)) allPackages.add(pkg)
            }
            for (remote in remotePackages) {
                if (seen.add(remote.packageName)) allPackages.add(remote.packageName)
            }

            val list = ArrayList<AutoStartWakeApp>()
            for (pkg in allPackages) {
                if (pkg == context.packageName) continue
                try {
                    val flags = PackageManager.GET_PERMISSIONS.toLong()
                    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
                    }
                    val perms = pkgInfo.requestedPermissions ?: continue
                    val hasBoot = perms.contains("android.permission.RECEIVE_BOOT_COMPLETED")
                    val hasWake = perms.contains("android.permission.WAKE_LOCK")
                    if (!hasBoot && !hasWake) continue

                    val appInfo = pkgInfo.applicationInfo
                    val isSystem = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val label = if (appInfo != null) pm.getApplicationLabel(appInfo).toString() else pkg
                    list.add(
                        AutoStartWakeApp(
                            label = label,
                            packageName = pkg,
                            hasBootReceiver = hasBoot,
                            hasWakeLock = hasWake,
                            isSystemApp = isSystem
                        )
                    )
                } catch (_: Exception) {
                    // Skip unreadable apps
                }
            }
            list.sortedWith(
                compareByDescending<AutoStartWakeApp> { it.hasBootReceiver && it.hasWakeLock }
                    .thenBy { it.isSystemApp }
                    .thenBy { it.label.lowercase() }
            )
        }
}
