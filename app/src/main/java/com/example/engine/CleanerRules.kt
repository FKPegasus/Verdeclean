package com.example.engine

import com.example.data.model.CleanCandidate
import com.example.data.model.ScanCategory
import java.util.Locale

/**
 * Reglas puras de limpieza, normalización y seguridad (sin dependencias de Android Context)
 * compartidas entre el motor real, el ViewModel y las simulaciones anti-errores.
 */
object CleanerRules {
    private val copyParensRegex = Regex("""\s*\((\d+|copia|copy)(\s*\d*)?\)$""")
    private val copySuffixRegex = Regex("""[\s_-]+(copy|copia)([\s_-]*\d*)?$""")
    private val protectedSystemPrefixes = listOf(
        "android.",
        "com.android.",
        "com.google.android."
    )

    /**
     * Normaliza el título base de un archivo para agrupar duplicados únicamente por nombre coincidente,
     * preservando archivos sin extensión y archivos ocultos (p. ej. ".nomedia").
     */
    fun normalizeDuplicateTitle(name: String): String {
        val lower = name.trim().lowercase(Locale.ROOT)
        if (lower.isEmpty()) return ""
        val dotIdx = lower.lastIndexOf('.')
        val base = if (dotIdx > 0) lower.substring(0, dotIdx) else lower
        val ext = if (dotIdx > 0) lower.substring(dotIdx) else ""
        var cleaned = base.trim()
        // Aplica repetidamente para casos como "foto (1) - copia.jpg"
        repeat(3) {
            val next = cleaned
                .replace(copyParensRegex, "")
                .replace(copySuffixRegex, "")
                .trimEnd('-', '_', ' ')
                .trim()
            if (next == cleaned) return@repeat
            cleaned = next
        }
        return cleaned.ifEmpty { base } + ext
    }

    /**
     * Construye un identificador de grupo único que nunca colisiona entre archivos con distinto
     * título o tamaño aunque la verificación SHA-256 esté desactivada.
     */
    fun buildDuplicateGroupId(
        hashOrSizeKey: String,
        normalizedTitle: String,
        sizeBytes: Long,
        requireMatchingTitle: Boolean
    ): String {
        val prefix = hashOrSizeKey.take(10)
        val composite = if (requireMatchingTitle) "${normalizedTitle}_$sizeBytes" else "$sizeBytes"
        return "dup_${prefix}_${composite.hashCode().toUInt().toString(16)}"
    }

    /**
     * Protege paquetes críticos del sistema que no aparecen en la consulta de apps con lanzador.
     */
    fun isProtectedSystemPackageName(packageName: String): Boolean {
        val lower = packageName.lowercase(Locale.ROOT)
        return protectedSystemPrefixes.any { lower.startsWith(it) }
    }

    /**
     * Resuelve de forma segura qué elementos se pueden eliminar.
     * - Si se solicita una categoría concreta desde Inicio: nunca incluye originales de duplicados.
     * - Si se solicita desde el botón general / Limpiar: nunca hace fallback a borrar todo si no hay selección.
     */
    fun resolvePendingDeleteItems(
        candidates: List<CleanCandidate>,
        pendingDeleteCategory: ScanCategory?
    ): List<CleanCandidate> {
        return if (pendingDeleteCategory != null) {
            val catItems = candidates.filter { it.category == pendingDeleteCategory }
            val selectedSafe = catItems.filter { it.isSelected && !it.isOriginalInGroup }
            if (selectedSafe.isNotEmpty()) selectedSafe
            else catItems.filter { !it.isOriginalInGroup }
        } else {
            candidates.filter { it.isSelected }
        }
    }

    /**
     * Calcula cuántos bytes son realmente liberables (excluyendo originales protegidos y no seleccionados).
     */
    fun computeReclaimableBytes(candidates: List<CleanCandidate>): Long {
        return candidates.asSequence()
            .filter { it.isSelected && !it.isOriginalInGroup }
            .sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }

    /**
     * Aplica selección inteligente en grupos de duplicados garantizando que siempre se preserve
     * exactamente un original por grupo (el más nuevo o el más antiguo).
     */
    fun applySmartDuplicateKeep(
        candidates: List<CleanCandidate>,
        keepNewest: Boolean
    ): List<CleanCandidate> {
        val groups = candidates
            .filter { it.category == ScanCategory.DUPLICATE && it.duplicateGroupId != null }
            .groupBy { it.duplicateGroupId!! }
        val keepIds = HashSet<String>()
        for ((_, items) in groups) {
            val chosen = if (keepNewest) items.maxByOrNull { it.lastModified }
            else items.minByOrNull { it.lastModified }
            if (chosen != null) keepIds.add(chosen.id)
        }
        return candidates.map { item ->
            if (item.category == ScanCategory.DUPLICATE && item.duplicateGroupId != null) {
                val isKeeper = item.id in keepIds
                item.copy(isOriginalInGroup = isKeeper, isSelected = !isKeeper)
            } else item
        }
    }

    /**
     * Determina si un archivo de respaldo de WhatsApp debe proponerse para borrado.
     * Siempre conserva el respaldo más reciente (si solo hay 1, devuelve lista vacía).
     */
    fun <T> selectOldWhatsAppBackups(items: List<T>, lastModifiedSelector: (T) -> Long): List<T> {
        if (items.size <= 1) return emptyList()
        return items.sortedByDescending(lastModifiedSelector).drop(1)
    }

    private val validPackageRegex = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    private val forbiddenSystemPrefixes = listOf(
        "/system", "/vendor", "/product", "/odm", "/boot", "/recovery", "/efs", "/proc", "/sys", "/dev"
    )
    private val forbiddenExactRoots = setOf(
        "/", "/data", "/storage", "/storage/emulated", "/storage/emulated/0", "/sdcard",
        "/storage/emulated/0/Android", "/storage/emulated/0/Android/data",
        "/storage/emulated/0/Android/obb", "/storage/emulated/0/Android/media",
        "/data/data", "/data/user", "/data/user/0"
    )

    fun isValidPackageName(packageName: String): Boolean = validPackageRegex.matches(packageName.trim())

    fun isSafeDeletablePath(path: String): Boolean {
        val clean = path.trim()
        if (clean.length < 4 || !clean.startsWith("/") || clean.contains("..")) return false
        val normalized = clean.trimEnd('/')
        if (normalized in forbiddenExactRoots) return false
        if (forbiddenSystemPrefixes.any { normalized == it || normalized.startsWith("$it/") }) return false
        return true
    }

    /**
     * Evalúa una regla de exclusión:
     * - Si comienza con "regex:" la compila como expresión regular segura (ignorando errores de sintaxis).
     * - En caso contrario busca subcadena sin distinguir mayúsculas/minúsculas.
     */
    fun matchesExclusionPattern(path: String, rawPattern: String): Boolean {
        val pattern = rawPattern.trim()
        if (pattern.isEmpty()) return false
        return if (pattern.startsWith("regex:", ignoreCase = true)) {
            val expr = pattern.substringAfter(':').trim()
            if (expr.isEmpty()) false
            else runCatching { Regex(expr, RegexOption.IGNORE_CASE).containsMatchIn(path) }.getOrDefault(false)
        } else {
            path.lowercase(Locale.ROOT).contains(pattern.lowercase(Locale.ROOT))
        }
    }

    /**
     * Distancia de Hamming entre dos huellas perceptuales dHash de 64 bits.
     * Valores <= 6 indican imágenes visualmente muy similares o duplicadas redimensionadas.
     */
    fun hammingDistance64(hashA: Long, hashB: Long): Int = java.lang.Long.bitCount(hashA xor hashB)
}
