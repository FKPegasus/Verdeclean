package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class BatchCacheState(
    val isRunning: Boolean = false,
    val currentPackage: String? = null,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val clickedStorageStep: Boolean = false
)

/**
 * Servicio opcional y opt-in para automatizar la limpieza de caché en Ajustes del sistema
 * (`com.android.settings`).
 * Soporta:
 * - Limpieza individual o cola por lotes de múltiples apps.
 * - Navegación de 2 pasos (entra a "Almacenamiento" si hace falta, luego toca "Borrar caché").
 * - Cancelación inmediata desde la app o desde la notificación de progreso.
 */
class CacheCleanAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var isAutomationArmed: Boolean = false

        private val batchQueue = ArrayDeque<String>()
        private val mainHandler = Handler(Looper.getMainLooper())
        private val _batchState = MutableStateFlow(BatchCacheState())
        val batchState: StateFlow<BatchCacheState> = _batchState.asStateFlow()

        private var appTimeoutRunnable: Runnable? = null

        fun startSingle(context: Context, packageName: String) {
            cancelBatch(context)
            isAutomationArmed = true
            _batchState.value = BatchCacheState(
                isRunning = true,
                currentPackage = packageName,
                completedCount = 0,
                totalCount = 1,
                clickedStorageStep = false
            )
            openAppSettings(context, packageName)
        }

        fun startBatch(context: Context, packages: List<String>) {
            val clean = packages.distinct().filter { it.isNotBlank() && it != context.packageName }
            if (clean.isEmpty()) return
            synchronized(batchQueue) {
                batchQueue.clear()
                batchQueue.addAll(clean)
            }
            isAutomationArmed = true
            advanceQueue(context.applicationContext, completed = 0, total = clean.size)
        }

        fun cancelBatch(context: Context? = null) {
            appTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            appTimeoutRunnable = null
            synchronized(batchQueue) { batchQueue.clear() }
            isAutomationArmed = false
            _batchState.value = BatchCacheState()
            context?.let { NotificationHelper.cancelBatchProgress(it) }
        }

        private fun advanceQueue(context: Context, completed: Int, total: Int) {
            appTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            val nextPkg = synchronized(batchQueue) { batchQueue.removeFirstOrNull() }
            if (nextPkg == null) {
                isAutomationArmed = false
                _batchState.value = BatchCacheState(
                    isRunning = false,
                    currentPackage = null,
                    completedCount = completed,
                    totalCount = total
                )
                NotificationHelper.showBatchCacheProgress(context, completed, total, currentApp = null)
                return
            }
            isAutomationArmed = true
            _batchState.value = BatchCacheState(
                isRunning = true,
                currentPackage = nextPkg,
                completedCount = completed,
                totalCount = total,
                clickedStorageStep = false
            )
            NotificationHelper.showBatchCacheProgress(context, completed, total, currentApp = nextPkg)
            openAppSettings(context, nextPkg)

            val runnable = Runnable {
                if (_batchState.value.isRunning && _batchState.value.currentPackage == nextPkg) {
                    advanceQueue(context, completed + 1, total)
                }
            }
            appTimeoutRunnable = runnable
            mainHandler.postDelayed(runnable, 4200L)
        }

        private fun openAppSettings(context: Context, packageName: String) {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    private val storageKeywords = listOf(
        "almacenamiento y caché",
        "almacenamiento",
        "storage & cache",
        "storage and cache",
        "storage",
        "espacio"
    )

    private val cacheKeywords = listOf(
        "borrar caché",
        "eliminar caché",
        "limpiar caché",
        "borrar datos de caché",
        "clear cache",
        "delete cache",
        "clean cache"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!isAutomationArmed || event == null) return
        val pkgName = event.packageName?.toString() ?: ""
        if (pkgName.isNotEmpty() && !pkgName.contains("settings", ignoreCase = true)) return

        val root = rootInActiveWindow ?: return
        try {
            val cacheNode = findClickableNodeByKeywords(root, cacheKeywords)
            if (cacheNode != null) {
                cacheNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                val state = _batchState.value
                if (state.isRunning && state.totalCount > 1) {
                    appTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
                    mainHandler.postDelayed({
                        if (_batchState.value.isRunning) {
                            advanceQueue(
                                applicationContext,
                                completed = state.completedCount + 1,
                                total = state.totalCount
                            )
                        }
                    }, 550L)
                } else {
                    isAutomationArmed = false
                    appTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
                    _batchState.value = BatchCacheState()
                    NotificationHelper.cancelBatchProgress(applicationContext)
                }
                return
            }

            // Paso 1: en Android 8–15 / Samsung / Xiaomi / Pixel hay que tocar primero "Almacenamiento"
            val current = _batchState.value
            if (!current.clickedStorageStep) {
                val storageNode = findClickableNodeByKeywords(root, storageKeywords)
                if (storageNode != null) {
                    _batchState.value = current.copy(clickedStorageStep = true)
                    storageNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
            }
        } finally {
            root.recycle()
        }
    }

    override fun onInterrupt() {
        cancelBatch(applicationContext)
    }

    private fun findClickableNodeByKeywords(
        node: AccessibilityNodeInfo?,
        keywords: List<String>
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString()?.lowercase(Locale.ROOT) ?: ""
        val desc = node.contentDescription?.toString()?.lowercase(Locale.ROOT) ?: ""
        val matches = keywords.any { kw -> text.contains(kw) || desc.contains(kw) }
        if (matches && node.isEnabled) {
            if (node.isClickable) return node
            // Muchos layouts de Ajustes ponen el TextView dentro de un LinearLayout/ConstraintLayout clickable
            var parent = node.parent
            var hops = 0
            while (parent != null && hops < 3) {
                if (parent.isClickable && parent.isEnabled) return parent
                parent = parent.parent
                hops++
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findClickableNodeByKeywords(child, keywords)
            if (match != null) return match
        }
        return null
    }
}
