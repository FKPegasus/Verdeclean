package com.example.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.IBinder
import com.example.BuildConfig
import com.example.shizuku.IVerdeCleanUserService
import com.example.shizuku.VerdeCleanUserService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku

enum class ShizukuConnectionState {
    NOT_INSTALLED,
    INSTALLED_STOPPED,
    RUNNING_NEEDS_PERMISSION,
    CONNECTED
}

data class ShizukuShellResult(
    val success: Boolean,
    val output: String,
    val exitCode: Int = if (success) 0 else -1
)

data class RemoteDirEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val isEmptyDir: Boolean,
    val sizeBytes: Long,
    val lastModified: Long
)

data class RemotePackageEntry(
    val packageName: String,
    val sourceDir: String,
    val isSystemApp: Boolean
)

/**
 * Puente oficial basado en Shizuku UserService (AIDL/Binder IPC).
 * Gestiona el ciclo de vida del servicio privilegiado sin depender de reflexión privada.
 */
object ShizukuBridge {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE_PERMISSION = 42088

    private val bindMutex = Mutex()
    @Volatile
    private var cachedService: IVerdeCleanUserService? = null
    @Volatile
    private var cachedArgs: Shizuku.UserServiceArgs? = null
    @Volatile
    private var pendingBinder: CompletableDeferred<IVerdeCleanUserService?>? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val svc = if (binder != null && binder.pingBinder()) {
                runCatching { IVerdeCleanUserService.Stub.asInterface(binder) }.getOrNull()
            } else null
            cachedService = svc
            pendingBinder?.complete(svc)
            pendingBinder = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            cachedService = null
            pendingBinder?.complete(null)
            pendingBinder = null
        }
    }

    fun getConnectionState(isInstalled: Boolean): ShizukuConnectionState {
        if (!isInstalled) return ShizukuConnectionState.NOT_INSTALLED
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) return ShizukuConnectionState.INSTALLED_STOPPED
        val granted = runCatching {
            !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        return if (granted) ShizukuConnectionState.CONNECTED
        else ShizukuConnectionState.RUNNING_NEEDS_PERMISSION
    }

    fun isReady(): Boolean {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) return false
        return runCatching {
            !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun requestPermission(): Boolean {
        return runCatching {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) return false
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
            Shizuku.requestPermission(REQUEST_CODE_PERMISSION)
            true
        }.getOrDefault(false)
    }

    fun openShizukuApp(context: Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching { context.startActivity(launch) }.isSuccess
        }
        return openShizukuStore(context)
    }

    fun openShizukuStore(context: Context): Boolean {
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$SHIZUKU_PACKAGE")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(marketIntent) }.isSuccess
    }

    fun unbind(context: Context? = null) {
        val args = cachedArgs ?: context?.let { buildArgs(it) }
        if (args != null) {
            runCatching { Shizuku.unbindUserService(args, serviceConnection, true) }
        }
        cachedService = null
        pendingBinder?.complete(null)
        pendingBinder = null
    }

    private fun buildArgs(context: Context): Shizuku.UserServiceArgs {
        return Shizuku.UserServiceArgs(
            ComponentName(context.packageName, VerdeCleanUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("vc_shizuku")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    suspend fun getService(context: Context, timeoutMs: Long = 4500L): IVerdeCleanUserService? {
        if (!isReady()) {
            cachedService = null
            return null
        }
        cachedService?.let { svc ->
            if (runCatching { svc.asBinder().pingBinder() }.getOrDefault(false)) {
                return svc
            }
            cachedService = null
        }
        return bindMutex.withLock {
            if (!isReady()) return@withLock null
            cachedService?.let { svc ->
                if (runCatching { svc.asBinder().pingBinder() }.getOrDefault(false)) {
                    return@withLock svc
                }
                cachedService = null
            }
            val deferred = CompletableDeferred<IVerdeCleanUserService?>()
            pendingBinder = deferred
            val args = buildArgs(context.applicationContext)
            cachedArgs = args
            val started = runCatching {
                Shizuku.bindUserService(args, serviceConnection)
            }.isSuccess
            if (!started) {
                pendingBinder = null
                return@withLock null
            }
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        }
    }

    suspend fun getRemoteUid(context: Context): Int = withContext(Dispatchers.IO) {
        val svc = getService(context) ?: return@withContext -1
        runCatching { svc.uid }.getOrDefault(-1)
    }

    suspend fun runCommand(context: Context, command: String): ShizukuShellResult = withContext(Dispatchers.IO) {
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            return@withContext ShizukuShellResult(false, "Shizuku no está en ejecución.")
        }
        if (!isReady()) {
            return@withContext ShizukuShellResult(false, "Falta conceder permiso de Shizuku a VerdeClean.")
        }
        val svc = getService(context)
            ?: return@withContext ShizukuShellResult(false, "No se pudo enlazar el UserService oficial de Shizuku.")
        parseShellJson(runCatching { svc.execShell(command) }.getOrNull())
    }

    suspend fun listDirectory(
        context: Context,
        path: String,
        maxEntries: Int = 2000,
        maxDepth: Int = 6
    ): List<RemoteDirEntry> = withContext(Dispatchers.IO) {
        val svc = getService(context) ?: return@withContext emptyList()
        val raw = runCatching { svc.listDirectory(path, maxEntries, maxDepth) }.getOrNull() ?: return@withContext emptyList()
        runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val p = obj.optString("path")
                    if (p.isBlank()) continue
                    add(
                        RemoteDirEntry(
                            path = p,
                            name = obj.optString("name", p.substringAfterLast('/')),
                            isDirectory = obj.optBoolean("isDir", false),
                            isEmptyDir = obj.optBoolean("isEmpty", false),
                            sizeBytes = obj.optLong("size", 0L).coerceAtLeast(0L),
                            lastModified = obj.optLong("lastModified", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun deletePath(context: Context, path: String): Boolean = withContext(Dispatchers.IO) {
        if (!CleanerRules.isSafeDeletablePath(path)) return@withContext false
        val svc = getService(context) ?: return@withContext false
        runCatching { svc.deletePath(path) }.getOrDefault(false)
    }

    suspend fun listPackages(context: Context, includeSystem: Boolean): List<RemotePackageEntry> =
        withContext(Dispatchers.IO) {
            val svc = getService(context) ?: return@withContext emptyList()
            val raw = runCatching { svc.listPackages(includeSystem) }.getOrNull() ?: return@withContext emptyList()
            runCatching {
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val pkg = obj.optString("packageName")
                        if (!CleanerRules.isValidPackageName(pkg)) continue
                        add(
                            RemotePackageEntry(
                                packageName = pkg,
                                sourceDir = obj.optString("sourceDir", ""),
                                isSystemApp = obj.optBoolean("isSystem", false)
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

    suspend fun forceStopPackage(context: Context, packageName: String): ShizukuShellResult =
        withContext(Dispatchers.IO) {
            if (!CleanerRules.isValidPackageName(packageName)) {
                return@withContext ShizukuShellResult(false, "Nombre de paquete inválido.")
            }
            val svc = getService(context)
                ?: return@withContext ShizukuShellResult(false, "UserService de Shizuku no disponible.")
            parseShellJson(runCatching { svc.forceStopPackage(packageName) }.getOrNull())
        }

    suspend fun trimCaches(context: Context): ShizukuShellResult = withContext(Dispatchers.IO) {
        val svc = getService(context)
            ?: return@withContext ShizukuShellResult(false, "UserService de Shizuku no disponible.")
        parseShellJson(runCatching { svc.trimCaches() }.getOrNull())
    }

    suspend fun setAppDisabled(context: Context, packageName: String, disabled: Boolean): ShizukuShellResult =
        withContext(Dispatchers.IO) {
            if (!CleanerRules.isValidPackageName(packageName)) {
                return@withContext ShizukuShellResult(false, "Nombre de paquete inválido.")
            }
            val svc = getService(context)
                ?: return@withContext ShizukuShellResult(false, "UserService de Shizuku no disponible.")
            parseShellJson(runCatching { svc.setAppDisabled(packageName, disabled) }.getOrNull())
        }

    private fun parseShellJson(raw: String?): ShizukuShellResult {
        if (raw.isNullOrBlank()) {
            return ShizukuShellResult(false, "Sin respuesta del UserService de Shizuku.")
        }
        return runCatching {
            val obj = JSONObject(raw)
            val code = obj.optInt("exitCode", -1)
            val stdout = obj.optString("stdout").trim()
            val stderr = obj.optString("stderr").trim()
            val combined = buildString {
                if (stdout.isNotEmpty()) append(stdout)
                if (stderr.isNotEmpty()) {
                    if (isNotEmpty()) append('\n')
                    append(stderr)
                }
                if (isEmpty()) append("Comando completado.")
                append("\n(Código de salida: $code)")
            }
            ShizukuShellResult(success = code == 0, output = combined, exitCode = code)
        }.getOrElse {
            ShizukuShellResult(false, "Respuesta inválida del UserService: ${it.message ?: "error"}")
        }
    }
}
