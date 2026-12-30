package com.example.shizuku

import android.os.Process
import androidx.annotation.Keep
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import kotlin.system.exitProcess

/**
 * Servicio privilegiado oficial de Shizuku (ejecutado vía app_process con UID de shell o root).
 * Reemplaza por completo la reflexión sobre Shizuku.newProcess().
 */
@Keep
class VerdeCleanUserService() : IVerdeCleanUserService.Stub() {

    private val packageRegex = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    private val forbiddenExactOrPrefixes = listOf(
        "/system",
        "/vendor",
        "/product",
        "/odm",
        "/boot",
        "/recovery",
        "/efs",
        "/proc",
        "/sys",
        "/dev"
    )

    override fun destroy() {
        Thread {
            runCatching { Thread.sleep(150L) }
            exitProcess(0)
        }.start()
    }

    override fun getUid(): Int = Process.myUid()

    override fun execShell(command: String?): String {
        val cmd = command?.trim().orEmpty()
        if (cmd.isEmpty()) {
            return JSONObject()
                .put("exitCode", -1)
                .put("stdout", "")
                .put("stderr", "Comando vacío")
                .toString()
        }
        return runProcess(listOf("sh", "-c", cmd))
    }

    override fun listDirectory(path: String?, maxEntries: Int, maxDepth: Int): String {
        val cleanPath = path?.trim().orEmpty()
        if (cleanPath.isEmpty()) return "[]"
        val safeMax = maxEntries.coerceIn(1, 5000)
        val safeDepth = maxDepth.coerceIn(0, 10)
        val root = File(cleanPath)
        val arr = JSONArray()
        if (!root.exists() || !root.canRead()) {
            // Fallback vía shell cuando SELinux restringe java.io.File en el UID shell
            return listDirectoryViaShell(cleanPath, safeMax, safeDepth)
        }
        val rootAbs = root.absolutePath.trimEnd('/')
        fun walk(dir: File, depth: Int) {
            if (depth > safeDepth || arr.length() >= safeMax) return
            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (child in children) {
                if (arr.length() >= safeMax) break
                val abs = child.absolutePath
                val isDir = child.isDirectory
                val isEmpty = if (isDir) (runCatching { child.listFiles().isNullOrEmpty() }.getOrDefault(false)) else false
                arr.put(
                    JSONObject().apply {
                        put("path", abs)
                        put("name", child.name)
                        put("isDir", isDir)
                        put("isEmpty", isEmpty)
                        put("size", if (isDir) 0L else child.length())
                        put("lastModified", child.lastModified())
                    }
                )
                if (isDir && depth < safeDepth && abs != rootAbs) {
                    walk(child, depth + 1)
                }
            }
        }
        walk(root, 0)
        if (arr.length() == 0) {
            val shellFallback = listDirectoryViaShell(cleanPath, safeMax, safeDepth)
            if (shellFallback != "[]") return shellFallback
        }
        return arr.toString()
    }

    private fun listDirectoryViaShell(cleanPath: String, maxEntries: Int, maxDepth: Int): String {
        val quoted = shellQuote(cleanPath)
        val findCmd = "find $quoted -maxdepth ${maxDepth + 1} -mindepth 1 -printf '%y|%s|%T@|%p\\n' 2>/dev/null | head -n $maxEntries"
        val resJson = runCatching { JSONObject(runProcess(listOf("sh", "-c", findCmd))) }.getOrNull()
        val stdout = resJson?.optString("stdout").orEmpty()
        if (stdout.isBlank()) {
            // Fallback sin -printf (algunos toybox antiguos no lo soportan)
            val simpleCmd = "find $quoted -maxdepth ${maxDepth + 1} -mindepth 1 2>/dev/null | head -n $maxEntries"
            val simpleJson = runCatching { JSONObject(runProcess(listOf("sh", "-c", simpleCmd))) }.getOrNull()
            val simpleOut = simpleJson?.optString("stdout").orEmpty()
            val fallbackArr = JSONArray()
            for (line in simpleOut.lineSequence()) {
                val p = line.trim()
                if (p.isEmpty()) continue
                val f = File(p)
                val isDir = f.isDirectory || !f.name.contains('.')
                fallbackArr.put(
                    JSONObject().apply {
                        put("path", p)
                        put("name", f.name)
                        put("isDir", isDir)
                        put("isEmpty", false)
                        put("size", if (isDir) 0L else f.length())
                        put("lastModified", f.lastModified())
                    }
                )
            }
            return fallbackArr.toString()
        }
        val arr = JSONArray()
        for (line in stdout.lineSequence()) {
            val parts = line.split('|', limit = 4)
            if (parts.size < 4) continue
            val type = parts[0]
            val size = parts[1].toLongOrNull() ?: 0L
            val modSec = parts[2].substringBefore('.').toLongOrNull() ?: 0L
            val p = parts[3]
            val name = p.substringAfterLast('/')
            if (name.isEmpty()) continue
            arr.put(
                JSONObject().apply {
                    put("path", p)
                    put("name", name)
                    put("isDir", type == "d")
                    put("isEmpty", false)
                    put("size", if (type == "d") 0L else size)
                    put("lastModified", modSec * 1000L)
                }
            )
        }
        return arr.toString()
    }

    override fun deletePath(path: String?): Boolean {
        val cleanPath = path?.trim().orEmpty()
        if (!isSafeTargetPath(cleanPath)) return false
        val target = File(cleanPath)
        val deletedJava = if (target.exists()) {
            runCatching {
                if (target.isDirectory) target.deleteRecursively() else target.delete()
            }.getOrDefault(false)
        } else false
        if (deletedJava && !target.exists()) return true

        val res = runCatching {
            JSONObject(runProcess(listOf("sh", "-c", "rm -rf -- ${shellQuote(cleanPath)}")))
        }.getOrNull()
        return res?.optInt("exitCode", -1) == 0 && !File(cleanPath).exists()
    }

    override fun listPackages(includeSystem: Boolean): String {
        val flag = if (includeSystem) "-f" else "-f -3"
        val resJson = runCatching { JSONObject(runProcess(listOf("sh", "-c", "pm list packages $flag"))) }.getOrNull()
        val stdout = resJson?.optString("stdout").orEmpty()
        val arr = JSONArray()
        val systemSet = if (includeSystem) {
            val sysJson = runCatching { JSONObject(runProcess(listOf("sh", "-c", "pm list packages -s"))) }.getOrNull()
            sysJson?.optString("stdout").orEmpty()
                .lineSequence()
                .mapNotNull { it.trim().removePrefix("package:").takeIf { pkg -> pkg.isNotEmpty() } }
                .toSet()
        } else emptySet()

        for (line in stdout.lineSequence()) {
            val trimmed = line.trim()
            if (!trimmed.startsWith("package:")) continue
            val payload = trimmed.removePrefix("package:")
            val sep = payload.lastIndexOf('=')
            if (sep <= 0) continue
            val apkPath = payload.substring(0, sep)
            val pkg = payload.substring(sep + 1)
            if (!packageRegex.matches(pkg)) continue
            arr.put(
                JSONObject().apply {
                    put("packageName", pkg)
                    put("sourceDir", apkPath)
                    put("isSystem", pkg in systemSet)
                }
            )
        }
        return arr.toString()
    }

    override fun forceStopPackage(packageName: String?): String {
        val pkg = packageName?.trim().orEmpty()
        if (!packageRegex.matches(pkg)) {
            return JSONObject().put("exitCode", -1).put("stdout", "").put("stderr", "Paquete inválido").toString()
        }
        return runProcess(listOf("am", "force-stop", pkg))
    }

    override fun trimCaches(): String {
        // Método oficial seguro en Android 13/14/15: libera cachés de todas las apps sin borrar datos de usuario
        return runProcess(listOf("pm", "trim-caches", "999999999999"))
    }

    override fun setAppDisabled(packageName: String?, disabled: Boolean): String {
        val pkg = packageName?.trim().orEmpty()
        if (!packageRegex.matches(pkg)) {
            return JSONObject().put("exitCode", -1).put("stdout", "").put("stderr", "Paquete inválido").toString()
        }
        val cmd = if (disabled) {
            listOf("pm", "disable-user", "--user", "0", pkg)
        } else {
            listOf("pm", "enable", pkg)
        }
        return runProcess(cmd)
    }

    private fun runProcess(args: List<String>): String {
        return try {
            val proc = ProcessBuilder(args).start()
            val stdout = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText().trim() }
            val stderr = BufferedReader(InputStreamReader(proc.errorStream)).use { it.readText().trim() }
            val code = proc.waitFor()
            JSONObject().apply {
                put("exitCode", code)
                put("stdout", stdout)
                put("stderr", stderr)
            }.toString()
        } catch (e: Exception) {
            JSONObject().apply {
                put("exitCode", -1)
                put("stdout", "")
                put("stderr", e.message ?: "Error al ejecutar proceso")
            }.toString()
        }
    }

    private fun isSafeTargetPath(path: String): Boolean {
        if (path.length < 4 || !path.startsWith("/") || path.contains("..")) return false
        val normalized = path.trimEnd('/')
        if (normalized == "/" || normalized == "/data" || normalized == "/storage" ||
            normalized == "/storage/emulated" || normalized == "/storage/emulated/0" ||
            normalized == "/sdcard" || normalized == "/storage/emulated/0/Android" ||
            normalized == "/storage/emulated/0/Android/data" ||
            normalized == "/storage/emulated/0/Android/obb" ||
            normalized == "/data/data"
        ) return false
        if (forbiddenExactOrPrefixes.any { normalized == it || normalized.startsWith("$it/") }) {
            return false
        }
        return true
    }

    private fun shellQuote(raw: String): String = "'${raw.replace("'", "'\"'\"'")}'"
}
