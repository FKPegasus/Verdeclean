package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CleanHistoryEntity
import com.example.data.local.CleanerPreferencesStore
import com.example.data.local.CleanerSettings
import com.example.data.local.ExclusionEntity
import com.example.data.local.NotificationStatEntity
import com.example.data.local.ScheduleConfigEntity
import com.example.data.local.VerdeDatabase
import com.example.data.local.VerdeRepository
import com.example.data.model.AppSortOrder
import com.example.data.model.AppTab
import com.example.data.model.AutoStartWakeApp
import com.example.data.model.CapabilityStatus
import com.example.data.model.CategoryTaskState
import com.example.data.model.CategoryTaskStatus
import com.example.data.model.CleanCandidate
import com.example.data.model.CleanResultBanner
import com.example.data.model.CommandExecutionLog
import com.example.data.model.DbVacuumResult
import com.example.data.model.InstalledAppInfo
import com.example.data.model.RamStatus
import com.example.data.model.ScanCategory
import com.example.data.model.StorageBreakdown
import com.example.data.model.StorageNode
import com.example.engine.ApkExporter
import com.example.engine.ByteFormatter
import com.example.engine.CleanerRules
import android.content.pm.PackageManager
import com.example.engine.DeviceTelemetry
import com.example.engine.PrivilegedScanner
import com.example.engine.RealScannerEngine
import com.example.engine.ShizukuBridge
import com.example.engine.ShizukuConnectionState
import com.example.engine.SystemMaintenanceEngine
import rikka.shizuku.Shizuku
import com.example.service.BatchCacheState
import com.example.service.CacheCleanAccessibilityService
import com.example.service.ScheduleManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val selectedTab: AppTab = AppTab.HOME,
    val selectedCleanerFilter: ScanCategory? = null,
    val storage: StorageBreakdown = StorageBreakdown(),
    val ram: RamStatus = RamStatus(),
    val capabilities: CapabilityStatus = CapabilityStatus(),
    val isScanning: Boolean = false,
    val activeScanCategory: ScanCategory? = null,
    val queuedCategories: List<ScanCategory> = emptyList(),
    val categoryStates: Map<ScanCategory, CategoryTaskState> = emptyMap(),
    val scanProgress: Float = 0f,
    val scanStatusText: String = "",
    val hasScannedOnce: Boolean = false,
    val scannedFilesCount: Int = 0,
    val excludedMatchesCount: Int = 0,
    val candidates: List<CleanCandidate> = emptyList(),
    val storageNodes: List<StorageNode> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = false,
    val appSearchQuery: String = "",
    val showSystemApps: Boolean = false,
    val appSortOrder: AppSortOrder = AppSortOrder.SIZE_DESC,
    val isCleaning: Boolean = false,
    val lastCleanBanner: CleanResultBanner? = null,
    val isJobScheduled: Boolean = false,
    val hasDemoSandbox: Boolean = false,
    val showConfirmDeleteDialog: Boolean = false,
    val pendingDeleteCategory: ScanCategory? = null,
    val messageSnackbar: String? = null,
    val ramReclaimCount: Int = 0,
    val lastRamFreedBytes: Long = 0L,
    val pendingApkExportApp: InstalledAppInfo? = null,
    val autoStartApps: List<AutoStartWakeApp> = emptyList(),
    val isLoadingAutoStart: Boolean = false,
    val isRunningCommand: Boolean = false,
    val activeCommandTitle: String = "",
    val isVacuumingDb: Boolean = false,
    val lastCommandLog: CommandExecutionLog? = null,
    val lastVacuumResult: DbVacuumResult? = null,
    val isVerifyingRoot: Boolean = false,
    val browserStack: List<StorageNode> = emptyList(),
    val browserChildren: List<StorageNode> = emptyList(),
    val isLoadingBrowser: Boolean = false,
    val dismissedTours: Set<String> = emptySet()
) {
    val selectedCandidates: List<CleanCandidate>
        get() = candidates.filter { it.isSelected }

    val pendingDeleteItems: List<CleanCandidate>
        get() = CleanerRules.resolvePendingDeleteItems(candidates, pendingDeleteCategory)

    val pendingDeleteBytes: Long
        get() = pendingDeleteItems.sumOf { it.sizeBytes }

    val totalCandidateBytes: Long
        get() = candidates.sumOf { it.sizeBytes }

    val reclaimableBytes: Long
        get() = CleanerRules.computeReclaimableBytes(candidates)

    val selectedBytes: Long
        get() = selectedCandidates.sumOf { it.sizeBytes }

    val activeTasksCount: Int
        get() = if (isScanning || activeScanCategory != null) 1 else 0

    val queuedTasksCount: Int
        get() = queuedCategories.size

    fun taskStateFor(category: ScanCategory): CategoryTaskState =
        categoryStates[category] ?: CategoryTaskState()

    fun bytesForCategory(category: ScanCategory): Long =
        candidates.filter { it.category == category }.sumOf { it.sizeBytes }

    fun countForCategory(category: ScanCategory): Int =
        candidates.count { it.category == category }
}

class VerdeCleanViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val telemetry = DeviceTelemetry(appContext)
    private val maintenance = SystemMaintenanceEngine(appContext)
    private val scanner = RealScannerEngine(appContext, telemetry, maintenance)
    private val repo = VerdeRepository(VerdeDatabase.getInstance(appContext).verdeDao())
    private val prefsStore = CleanerPreferencesStore(appContext)

    val batchCacheState: StateFlow<BatchCacheState> = CacheCleanAccessibilityService.batchState

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    private val _cleanerSettings = MutableStateFlow(CleanerSettings())
    val cleanerSettings: StateFlow<CleanerSettings> = _cleanerSettings.asStateFlow()

    private var activeScanJob: Job? = null
    private val scanQueue = ArrayDeque<ScanCategory>()

    val exclusions: StateFlow<List<ExclusionEntity>> = repo.exclusions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<CleanHistoryEntity>> = repo.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalReclaimedEver: StateFlow<Long> = repo.totalReclaimedBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val scheduleConfig: StateFlow<ScheduleConfigEntity?> = repo.schedule
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val notificationStats: StateFlow<List<NotificationStatEntity>> = repo.notificationStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshTelemetry()
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        refreshTelemetry()
    }
    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == ShizukuBridge.REQUEST_CODE_PERMISSION) {
            refreshTelemetry()
            val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                "¡Shizuku conectado! Ya puedes ejecutar optimizaciones con un toque."
            } else {
                "Permiso de Shizuku no concedido."
            }
            _uiState.update { it.copy(messageSnackbar = msg) }
        }
    }

    init {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        }
        viewModelScope.launch {
            prefsStore.settingsFlow.collect { loaded ->
                _cleanerSettings.value = loaded
                if (!_settingsLoaded.value) {
                    _settingsLoaded.value = true
                }
            }
        }
        viewModelScope.launch {
            repo.ensureDefaults()
            val initialSettings = prefsStore.getCurrent()
            repo.pruneHistoryOlderThan(initialSettings.historyRetentionDays)
            refreshTelemetry()
            loadInstalledApps()
            loadAutoStartApps()
        }
    }

    override fun onCleared() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        }
        ShizukuBridge.unbind(appContext)
        super.onCleared()
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == AppTab.HOME || tab == AppTab.CONTROL) {
            refreshTelemetry()
        }
    }

    fun openCleanerWithFilter(category: ScanCategory?) {
        _uiState.update {
            it.copy(
                selectedTab = AppTab.CLEANER,
                selectedCleanerFilter = category
            )
        }
    }

    fun setCleanerFilter(category: ScanCategory?) {
        _uiState.update { it.copy(selectedCleanerFilter = category) }
    }

    fun refreshTelemetry() {
        viewModelScope.launch(Dispatchers.IO) {
            val ram = telemetry.readRamStatus()
            val shizukuUid = if (ShizukuBridge.isReady() &&
                cleanerSettings.value.useShizukuAccess != CleanerSettings.CHOICE_DISABLED
            ) {
                ShizukuBridge.getRemoteUid(appContext)
            } else -1
            val caps = telemetry.readCapabilities(shizukuUid = shizukuUid)
            val appsBytes = _uiState.value.installedApps.sumOf { it.apkSizeBytes }
            val storage = telemetry.readStorageBreakdown(
                appsBytes = appsBytes,
                scannedBytes = _uiState.value.storage.scannedTotalBytes
            )
            val scheduled = ScheduleManager.isJobScheduled(appContext)
            val hasDemo = scanner.hasDemoWorkspace()
            _uiState.update {
                it.copy(
                    storage = storage,
                    ram = ram,
                    capabilities = caps,
                    isJobScheduled = scheduled,
                    hasDemoSandbox = hasDemo
                )
            }
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val remotePackages = withContext(Dispatchers.IO) {
                if (ShizukuBridge.isReady() && cleanerSettings.value.useShizukuAccess != CleanerSettings.CHOICE_DISABLED) {
                    ShizukuBridge.listPackages(appContext, includeSystem = true)
                } else emptyList()
            }
            val apps = withContext(Dispatchers.IO) { telemetry.readInstalledApps(remotePackages) }
            val totalAppBytes = apps.sumOf { it.apkSizeBytes }
            _uiState.update { state ->
                state.copy(
                    installedApps = apps,
                    isLoadingApps = false,
                    storage = state.storage.copy(appsEstimatedBytes = totalAppBytes)
                )
            }
        }
    }

    fun scanCategory(category: ScanCategory) {
        if (_uiState.value.isCleaning) return
        val currentState = _uiState.value
        if (currentState.activeScanCategory == category || category in scanQueue) return

        if (activeScanJob?.isActive == true) {
            scanQueue.addLast(category)
            _uiState.update { state ->
                val updatedMap = state.categoryStates.toMutableMap().apply {
                    put(
                        category,
                        CategoryTaskState(
                            status = CategoryTaskStatus.QUEUED,
                            stageTitle = "En cola",
                            detail = "Esperando turno…",
                            progress = 0f
                        )
                    )
                }
                state.copy(
                    queuedCategories = scanQueue.toList(),
                    categoryStates = updatedMap
                )
            }
            return
        }

        launchSingleCategoryScan(category)
    }

    private fun launchSingleCategoryScan(category: ScanCategory) {
        activeScanJob = viewModelScope.launch {
            _uiState.update { state ->
                val updatedMap = state.categoryStates.toMutableMap().apply {
                    put(
                        category,
                        CategoryTaskState(
                            status = CategoryTaskStatus.SCANNING,
                            stageTitle = "Generando rutas de búsqueda",
                            detail = category.label,
                            progress = 0.08f
                        )
                    )
                }
                state.copy(
                    isScanning = true,
                    activeScanCategory = category,
                    queuedCategories = scanQueue.toList(),
                    categoryStates = updatedMap,
                    scanProgress = 0.08f,
                    scanStatusText = "Analizando ${category.label}…",
                    lastCleanBanner = null
                )
            }
            try {
                val activeExclusions = withContext(Dispatchers.IO) { repo.getActiveExclusions() }
                val activeSettings = cleanerSettings.value
                val result = scanner.runFullScan(
                    exclusions = activeExclusions,
                    targetCategories = setOf(category),
                    settings = activeSettings
                ) { update ->
                    _uiState.update { state ->
                        val updatedMap = state.categoryStates.toMutableMap().apply {
                            put(
                                category,
                                CategoryTaskState(
                                    status = CategoryTaskStatus.SCANNING,
                                    stageTitle = update.stageTitle,
                                    detail = update.detail,
                                    progress = update.progress.coerceIn(0.05f, 0.99f)
                                )
                            )
                        }
                        state.copy(
                            scanStatusText = "${update.stageTitle}: ${update.detail}",
                            scanProgress = update.progress,
                            categoryStates = updatedMap
                        )
                    }
                }
                val caps = withContext(Dispatchers.IO) { telemetry.readCapabilities() }
                val ram = withContext(Dispatchers.IO) { telemetry.readRamStatus() }
                val appsBytes = _uiState.value.installedApps.sumOf { it.apkSizeBytes }
                val storage = withContext(Dispatchers.IO) {
                    telemetry.readStorageBreakdown(appsBytes, result.scannedTotalBytes)
                }
                _uiState.update { state ->
                    val merged = (state.candidates.filterNot { it.category == category } + result.candidates)
                        .sortedWith(compareBy<CleanCandidate> { it.category.ordinal }.thenByDescending { it.sizeBytes })
                    val updatedMap = state.categoryStates.toMutableMap().apply {
                        put(category, buildCategoryResultState(result.candidates, emptyAsClean = true))
                    }
                    state.copy(
                        isScanning = false,
                        activeScanCategory = null,
                        hasScannedOnce = true,
                        scanProgress = 1f,
                        scanStatusText = "",
                        candidates = merged,
                        storageNodes = if (result.storageNodes.isNotEmpty()) result.storageNodes else state.storageNodes,
                        scannedFilesCount = result.scannedFilesCount,
                        excludedMatchesCount = result.excludedCount,
                        categoryStates = updatedMap,
                        storage = storage,
                        ram = ram,
                        capabilities = caps,
                        hasDemoSandbox = scanner.hasDemoWorkspace()
                    )
                }
                runNextQueuedCategoryIfAny()
            } catch (_: CancellationException) {
                _uiState.update { state ->
                    val updatedMap = state.categoryStates.toMutableMap().apply {
                        val existing = state.candidates.filter { it.category == category }
                        put(category, buildCategoryResultState(existing, emptyAsClean = false))
                    }
                    state.copy(
                        isScanning = false,
                        activeScanCategory = null,
                        scanProgress = 0f,
                        scanStatusText = "",
                        categoryStates = updatedMap
                    )
                }
                runNextQueuedCategoryIfAny()
            }
        }
    }

    private fun runNextQueuedCategoryIfAny() {
        val next = scanQueue.removeFirstOrNull()
        if (next != null) {
            launchSingleCategoryScan(next)
        } else {
            _uiState.update { it.copy(queuedCategories = emptyList()) }
        }
    }

    fun startScan(navigateToCleaner: Boolean = false) {
        if (_uiState.value.isScanning || _uiState.value.isCleaning) return
        scanQueue.clear()
        activeScanJob = viewModelScope.launch {
            val allCats = ScanCategory.entries
            val initialMap = allCats.mapIndexed { idx, cat ->
                cat to if (idx == 0) {
                    CategoryTaskState(
                        status = CategoryTaskStatus.SCANNING,
                        stageTitle = "Generando rutas de búsqueda",
                        detail = "Preparando análisis…",
                        progress = 0.08f
                    )
                } else {
                    CategoryTaskState(
                        status = CategoryTaskStatus.QUEUED,
                        stageTitle = "En cola",
                        detail = "Esperando turno…",
                        progress = 0f
                    )
                }
            }.toMap()
            val queued = allCats.drop(1)
            _uiState.update {
                it.copy(
                    isScanning = true,
                    activeScanCategory = allCats.first(),
                    queuedCategories = queued,
                    categoryStates = initialMap,
                    scanProgress = 0.05f,
                    scanStatusText = "Preparando motor de análisis…",
                    lastCleanBanner = null
                )
            }
            try {
                val activeExclusions = withContext(Dispatchers.IO) { repo.getActiveExclusions() }
                val activeSettings = cleanerSettings.value
                val completedCats = HashSet<ScanCategory>()
                val result = scanner.runFullScan(
                    exclusions = activeExclusions,
                    settings = activeSettings
                ) { update ->
                    _uiState.update { state ->
                        val updatedMap = state.categoryStates.toMutableMap()
                        val targetCat = update.category ?: state.activeScanCategory ?: ScanCategory.SYSTEM
                        if (state.activeScanCategory != null && state.activeScanCategory != targetCat && update.category != null) {
                            completedCats.add(state.activeScanCategory)
                            updatedMap[state.activeScanCategory] = CategoryTaskState(
                                status = CategoryTaskStatus.SCANNING,
                                stageTitle = "Finalizando…",
                                detail = state.activeScanCategory.label,
                                progress = 0.96f
                            )
                        }
                        if (update.category != null) {
                            updatedMap[targetCat] = CategoryTaskState(
                                status = CategoryTaskStatus.SCANNING,
                                stageTitle = update.stageTitle,
                                detail = update.detail,
                                progress = update.progress.coerceIn(0.05f, 0.99f)
                            )
                        }
                        val remainingQueued = allCats.filter { cat ->
                            cat != targetCat && cat !in completedCats &&
                                updatedMap[cat]?.status == CategoryTaskStatus.QUEUED
                        }
                        state.copy(
                            activeScanCategory = if (update.category != null) targetCat else state.activeScanCategory,
                            queuedCategories = remainingQueued,
                            categoryStates = updatedMap,
                            scanStatusText = "${update.stageTitle}: ${update.detail}",
                            scanProgress = update.progress
                        )
                    }
                }
                val caps = withContext(Dispatchers.IO) { telemetry.readCapabilities() }
                val ram = withContext(Dispatchers.IO) { telemetry.readRamStatus() }
                val appsBytes = _uiState.value.installedApps.sumOf { it.apkSizeBytes }
                val storage = withContext(Dispatchers.IO) {
                    telemetry.readStorageBreakdown(appsBytes, result.scannedTotalBytes)
                }
                val finalMap = allCats.associateWith { cat ->
                    val items = result.candidates.filter { it.category == cat }
                    buildCategoryResultState(items, emptyAsClean = true)
                }
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        activeScanCategory = null,
                        queuedCategories = emptyList(),
                        categoryStates = finalMap,
                        hasScannedOnce = true,
                        scanProgress = 1f,
                        scanStatusText = "",
                        candidates = result.candidates,
                        storageNodes = result.storageNodes,
                        scannedFilesCount = result.scannedFilesCount,
                        excludedMatchesCount = result.excludedCount,
                        storage = storage,
                        ram = ram,
                        capabilities = caps,
                        hasDemoSandbox = scanner.hasDemoWorkspace(),
                        selectedTab = if (navigateToCleaner) AppTab.CLEANER else it.selectedTab
                    )
                }
            } catch (_: CancellationException) {
                resetCancelledCards()
            }
        }
    }

    fun cancelCategoryScan(category: ScanCategory) {
        if (category in scanQueue) {
            scanQueue.remove(category)
            _uiState.update { state ->
                val updatedMap = state.categoryStates.toMutableMap().apply {
                    val existing = state.candidates.filter { it.category == category }
                    put(category, buildCategoryResultState(existing, emptyAsClean = false))
                }
                state.copy(
                    queuedCategories = scanQueue.toList(),
                    categoryStates = updatedMap,
                    messageSnackbar = "Tarea eliminada de la cola"
                )
            }
            return
        }
        if (_uiState.value.activeScanCategory == category) {
            activeScanJob?.cancel()
            _uiState.update { it.copy(messageSnackbar = "Escaneo cancelado") }
        }
    }

    fun cancelAllScans() {
        scanQueue.clear()
        val job = activeScanJob
        if (job?.isActive == true) {
            job.cancel()
        }
        resetCancelledCards()
        _uiState.update { it.copy(messageSnackbar = "Escaneo cancelado") }
    }

    private fun resetCancelledCards() {
        _uiState.update { state ->
            val updatedMap = state.categoryStates.toMutableMap()
            ScanCategory.entries.forEach { cat ->
                val status = updatedMap[cat]?.status
                if (status == CategoryTaskStatus.SCANNING || status == CategoryTaskStatus.QUEUED) {
                    val existing = state.candidates.filter { it.category == cat }
                    updatedMap[cat] = buildCategoryResultState(existing, emptyAsClean = false)
                }
            }
            state.copy(
                isScanning = false,
                activeScanCategory = null,
                queuedCategories = emptyList(),
                scanProgress = 0f,
                scanStatusText = "",
                categoryStates = updatedMap
            )
        }
    }

    fun dismissCategoryResult(category: ScanCategory) {
        _uiState.update { state ->
            val updatedMap = state.categoryStates.toMutableMap().apply {
                put(category, CategoryTaskState(status = CategoryTaskStatus.IDLE))
            }
            state.copy(
                candidates = state.candidates.filterNot { it.category == category },
                categoryStates = updatedMap
            )
        }
    }

    private fun syncCategoryStatesFromCandidates(
        current: Map<ScanCategory, CategoryTaskState>,
        candidates: List<CleanCandidate>,
        cleanedCategories: Set<ScanCategory> = emptySet()
    ): Map<ScanCategory, CategoryTaskState> {
        val map = current.toMutableMap()
        ScanCategory.entries.forEach { cat ->
            val state = map[cat]
            if (state?.status == CategoryTaskStatus.SCANNING || state?.status == CategoryTaskStatus.QUEUED) {
                return@forEach
            }
            val items = candidates.filter { it.category == cat }
            val resultState = buildCategoryResultState(items, emptyAsClean = false)
            when {
                resultState.status == CategoryTaskStatus.HAS_RESULTS -> map[cat] = resultState
                cat in cleanedCategories -> map[cat] = CategoryTaskState(status = CategoryTaskStatus.IDLE)
                state?.status == CategoryTaskStatus.HAS_RESULTS -> map[cat] = CategoryTaskState(status = CategoryTaskStatus.IDLE)
            }
        }
        return map
    }

    private fun buildCategoryResultState(
        items: List<CleanCandidate>,
        emptyAsClean: Boolean
    ): CategoryTaskState {
        val deletable = items.filter { !it.isOriginalInGroup }
        return if (deletable.isNotEmpty()) {
            CategoryTaskState(
                status = CategoryTaskStatus.HAS_RESULTS,
                itemCount = deletable.size,
                totalBytes = deletable.sumOf { it.sizeBytes },
                progress = 1f
            )
        } else {
            CategoryTaskState(
                status = if (emptyAsClean) CategoryTaskStatus.CLEAN else CategoryTaskStatus.IDLE,
                progress = if (emptyAsClean) 1f else 0f
            )
        }
    }

    fun createSafeDemoJunkAndScan() {
        viewModelScope.launch {
            scanner.createSafeDemoWorkspace()
            _uiState.update {
                it.copy(
                    hasDemoSandbox = true,
                    messageSnackbar = "Archivos de prueba seguros creados. Escaneando…"
                )
            }
            startScan(navigateToCleaner = true)
        }
    }

    fun toggleCandidate(id: String) {
        _uiState.update { state ->
            state.copy(
                candidates = state.candidates.map {
                    if (it.id == id) it.copy(isSelected = !it.isSelected) else it
                }
            )
        }
    }

    fun setAllVisibleSelected(selected: Boolean) {
        val filter = _uiState.value.selectedCleanerFilter
        _uiState.update { state ->
            state.copy(
                candidates = state.candidates.map { item ->
                    val matches = filter == null || item.category == filter
                    if (matches && !item.isOriginalInGroup) item.copy(isSelected = selected)
                    else item
                }
            )
        }
    }

    fun applySmartDuplicateSelection(keepNewest: Boolean) {
        _uiState.update { state ->
            state.copy(
                candidates = CleanerRules.applySmartDuplicateKeep(state.candidates, keepNewest),
                messageSnackbar = if (keepNewest) {
                    "Duplicados: conservando la copia más reciente"
                } else {
                    "Duplicados: conservando la copia más antigua"
                }
            )
        }
    }

    fun protectCandidate(candidate: CleanCandidate) {
        viewModelScope.launch {
            repo.addExclusion(
                pattern = candidate.displayPath,
                label = candidate.name
            )
            _uiState.update { state ->
                val remaining = state.candidates.filterNot { it.id == candidate.id }
                state.copy(
                    candidates = remaining,
                    categoryStates = syncCategoryStatesFromCandidates(
                        current = state.categoryStates,
                        candidates = remaining
                    ),
                    excludedMatchesCount = state.excludedMatchesCount + 1,
                    messageSnackbar = "Protegido en la lista de exclusión: ${candidate.name}"
                )
            }
        }
    }

    fun requestDeleteCategory(category: ScanCategory) {
        val targets = CleanerRules.resolvePendingDeleteItems(_uiState.value.candidates, category)
        if (targets.isEmpty()) {
            _uiState.update {
                it.copy(
                    messageSnackbar = if (category == ScanCategory.DUPLICATE) {
                        "Solo queda el archivo original protegido en Deduplicador."
                    } else {
                        "No hay elementos seleccionados para eliminar."
                    }
                )
            }
            return
        }
        if (!cleanerSettings.value.confirmBeforeDelete) {
            _uiState.update { it.copy(pendingDeleteCategory = category) }
            confirmDeleteSelected()
            return
        }
        _uiState.update {
            it.copy(
                pendingDeleteCategory = category,
                showConfirmDeleteDialog = true
            )
        }
    }

    fun requestConfirmDelete() {
        val targets = CleanerRules.resolvePendingDeleteItems(_uiState.value.candidates, null)
        if (targets.isEmpty()) {
            _uiState.update { it.copy(messageSnackbar = "Selecciona al menos un elemento para limpiar.") }
            return
        }
        if (!cleanerSettings.value.confirmBeforeDelete) {
            _uiState.update { it.copy(pendingDeleteCategory = null) }
            confirmDeleteSelected()
            return
        }
        _uiState.update {
            it.copy(
                pendingDeleteCategory = null,
                showConfirmDeleteDialog = true
            )
        }
    }

    fun updateCleanerSettings(transform: (CleanerSettings) -> CleanerSettings) {
        viewModelScope.launch {
            val prevRetention = cleanerSettings.value.historyRetentionDays
            prefsStore.update(transform)
            val newRetention = prefsStore.getCurrent().historyRetentionDays
            if (newRetention != prevRetention) {
                withContext(Dispatchers.IO) { repo.pruneHistoryOlderThan(newRetention) }
            }
        }
    }

    fun dismissSetupBanner() {
        updateCleanerSettings { it.copy(setupBannerDismissed = true) }
    }

    fun resetCleanerSettings() {
        viewModelScope.launch {
            prefsStore.resetAll()
            _uiState.update { it.copy(messageSnackbar = "Filtros restablecidos a valores recomendados.") }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val allExclusions = repo.getAllExclusions()
                val payload = prefsStore.buildBackupPayload(cleanerSettings.value, allExclusions)
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                } ?: error("No se pudo abrir el archivo de destino.")
            }
            _uiState.update {
                it.copy(
                    messageSnackbar = if (result.isSuccess) "Copia de seguridad guardada correctamente."
                    else "Error al guardar copia de seguridad."
                )
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val parsed = runCatching {
                val text = appContext.contentResolver.openInputStream(uri)?.use { inp ->
                    inp.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("No se pudo leer el archivo.")
                prefsStore.parseBackupPayload(text).getOrThrow()
            }
            parsed.onSuccess { (importedSettings, importedExclusions) ->
                prefsStore.update { importedSettings }
                val existingPatterns = repo.getActiveExclusions().map { it.pattern.lowercase() }.toSet()
                importedExclusions.forEach { (pattern, label) ->
                    if (pattern.lowercase() !in existingPatterns) {
                        repo.addExclusion(pattern, label)
                    }
                }
                _uiState.update {
                    it.copy(messageSnackbar = "Configuración restaurada (${importedExclusions.size} exclusiones).")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(messageSnackbar = err.message ?: "Archivo de respaldo no válido.")
                }
            }
        }
    }

    fun dismissConfirmDelete() {
        _uiState.update {
            it.copy(
                showConfirmDeleteDialog = false,
                pendingDeleteCategory = null
            )
        }
    }

    fun confirmDeleteSelected() {
        val stateSnap = _uiState.value
        val toDelete = stateSnap.pendingDeleteItems
        if (toDelete.isEmpty()) return
        val touchedCats = toDelete.map { it.category }.toSet()
        viewModelScope.launch {
            _uiState.update { it.copy(showConfirmDeleteDialog = false, pendingDeleteCategory = null, isCleaning = true) }
            val activeSettings = cleanerSettings.value
            val shizukuAllowed = ShizukuBridge.isReady() && activeSettings.useShizukuAccess != CleanerSettings.CHOICE_DISABLED
            val rootAllowed = telemetry.isRootVerified() && activeSettings.useRootAccess != CleanerSettings.CHOICE_DISABLED
            val result = scanner.deleteCandidates(
                candidates = toDelete,
                forceStopBeforeClean = activeSettings.appForceStopBeforeClean,
                shizukuAllowed = shizukuAllowed,
                rootAllowed = rootAllowed
            )
            val summary = toDelete
                .filter { it.id in result.deletedIds }
                .map { it.category.label }
                .distinct()
                .joinToString(", ")
                .ifBlank { "Limpieza general" }

            repo.logClean(
                moduleSummary = summary,
                itemsDeleted = result.deletedCount,
                bytesReclaimed = result.reclaimedBytes,
                isScheduled = false
            )
            val updatedCandidates = _uiState.value.candidates.filterNot { it.id in result.deletedIds }
            val ram = withContext(Dispatchers.IO) { telemetry.readRamStatus() }
            val storage = withContext(Dispatchers.IO) {
                telemetry.readStorageBreakdown(
                    appsBytes = _uiState.value.installedApps.sumOf { it.apkSizeBytes },
                    scannedBytes = _uiState.value.storage.scannedTotalBytes
                )
            }
            _uiState.update { state ->
                state.copy(
                    isCleaning = false,
                    candidates = updatedCandidates,
                    categoryStates = syncCategoryStatesFromCandidates(
                        current = state.categoryStates,
                        candidates = updatedCandidates,
                        cleanedCategories = touchedCats
                    ),
                    storage = storage,
                    ram = ram,
                    hasDemoSandbox = scanner.hasDemoWorkspace(),
                    lastCleanBanner = CleanResultBanner(
                        itemsDeleted = result.deletedCount,
                        bytesReclaimed = result.reclaimedBytes
                    ),
                    messageSnackbar = "¡Listo! ${result.deletedCount} elemento(s) eliminados · ${ByteFormatter.format(result.reclaimedBytes)} liberados"
                )
            }
        }
    }

    fun dismissCleanBanner() {
        _uiState.update { it.copy(lastCleanBanner = null) }
    }

    fun onSafFolderGranted(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                appContext.contentResolver.takePersistableUriPermission(uri, flags)
            }.onFailure {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            refreshTelemetry()
            _uiState.update { it.copy(messageSnackbar = "Carpeta vinculada. Escaneando…") }
            startScan(navigateToCleaner = false)
        }
    }

    fun revokeSafFolder(uriString: String) {
        viewModelScope.launch {
            runCatching {
                val uri = Uri.parse(uriString)
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                appContext.contentResolver.releasePersistableUriPermission(uri, flags)
            }
            refreshTelemetry()
            startScan(navigateToCleaner = false)
        }
    }

    fun addExclusion(pattern: String, label: String) {
        viewModelScope.launch {
            repo.addExclusion(pattern, label)
            _uiState.update { it.copy(messageSnackbar = "Regla de exclusión guardada.") }
        }
    }

    fun toggleExclusion(entry: ExclusionEntity) {
        viewModelScope.launch { repo.toggleExclusion(entry) }
    }

    fun deleteExclusion(entry: ExclusionEntity) {
        viewModelScope.launch { repo.removeExclusion(entry) }
    }

    fun updateSchedule(config: ScheduleConfigEntity) {
        viewModelScope.launch {
            repo.saveSchedule(config)
            ScheduleManager.syncSchedule(appContext, config)
            _uiState.update {
                it.copy(
                    isJobScheduled = ScheduleManager.isJobScheduled(appContext),
                    messageSnackbar = if (config.isEnabled) {
                        "Programación activada (cada ${config.intervalHours} h)"
                    } else {
                        "Limpieza automática pausada"
                    }
                )
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
            _uiState.update { it.copy(messageSnackbar = "Historial vaciado.") }
        }
    }

    fun reclaimRamSoft() {
        viewModelScope.launch(Dispatchers.IO) {
            val before = telemetry.readRamStatus()
            val after = telemetry.triggerSoftRamReclaim()
            val delta = (after.availableBytes - before.availableBytes).coerceAtLeast(0L)
            _uiState.update {
                it.copy(
                    ram = after,
                    ramReclaimCount = it.ramReclaimCount + 1,
                    lastRamFreedBytes = delta,
                    messageSnackbar = if (delta > 0L) {
                        "Memoria liberada de forma segura: ${ByteFormatter.format(delta)}"
                    } else {
                        "La RAM ya está optimizada por el sistema Android."
                    }
                )
            }
        }
    }

    fun setAppSearchQuery(q: String) {
        _uiState.update { it.copy(appSearchQuery = q) }
    }

    fun setShowSystemApps(show: Boolean) {
        _uiState.update { it.copy(showSystemApps = show) }
    }

    fun setAppSortOrder(order: AppSortOrder) {
        _uiState.update { it.copy(appSortOrder = order) }
    }

    fun openAppDetails(packageName: String, armAccessibility: Boolean = false) {
        if (armAccessibility && _uiState.value.capabilities.accessibilityEnabled) {
            CacheCleanAccessibilityService.startSingle(appContext, packageName)
        } else {
            telemetry.openAppDetails(packageName)
        }
    }

    fun startBatchCacheClean(packages: List<String>) {
        if (!_uiState.value.capabilities.accessibilityEnabled) {
            _uiState.update { it.copy(messageSnackbar = "Activa primero el servicio opcional de Accesibilidad.") }
            return
        }
        val clean = packages.distinct().filter { it != appContext.packageName }
        if (clean.isEmpty()) {
            _uiState.update { it.copy(messageSnackbar = "No hay apps visibles para limpiar en lote.") }
            return
        }
        CacheCleanAccessibilityService.startBatch(appContext, clean)
        _uiState.update { it.copy(messageSnackbar = "Limpieza por lotes iniciada (${clean.size} apps).") }
    }

    fun cancelBatchCacheClean() {
        CacheCleanAccessibilityService.cancelBatch(appContext)
        _uiState.update { it.copy(messageSnackbar = "Limpieza por lotes cancelada.") }
    }

    fun dismissTour(tourKey: String) {
        _uiState.update { it.copy(dismissedTours = it.dismissedTours + tourKey) }
    }

    fun browseStorageNode(node: StorageNode) {
        if (!node.isDirectory) return
        viewModelScope.launch {
            val newStack = _uiState.value.browserStack + node
            _uiState.update { it.copy(browserStack = newStack, isLoadingBrowser = true) }
            val children = withContext(Dispatchers.IO) {
                PrivilegedScanner.browseChildren(appContext, node, maintenance)
            }
            _uiState.update { it.copy(browserChildren = children, isLoadingBrowser = false) }
        }
    }

    fun navigateStorageBrowserBack() {
        val currentStack = _uiState.value.browserStack
        if (currentStack.isEmpty()) return
        val newStack = currentStack.dropLast(1)
        if (newStack.isEmpty()) {
            _uiState.update { it.copy(browserStack = emptyList(), browserChildren = emptyList(), isLoadingBrowser = false) }
            return
        }
        val parent = newStack.last()
        viewModelScope.launch {
            _uiState.update { it.copy(browserStack = newStack, isLoadingBrowser = true) }
            val children = withContext(Dispatchers.IO) {
                PrivilegedScanner.browseChildren(appContext, parent, maintenance)
            }
            _uiState.update { it.copy(browserChildren = children, isLoadingBrowser = false) }
        }
    }

    fun deleteStorageBrowserNode(node: StorageNode) {
        viewModelScope.launch {
            val ok = scanner.deleteStorageNode(node)
            if (ok) {
                _uiState.update { state ->
                    state.copy(
                        browserChildren = state.browserChildren.filterNot { it.id == node.id },
                        storageNodes = state.storageNodes.filterNot { it.id == node.id },
                        messageSnackbar = "Eliminado: ${node.name}"
                    )
                }
            } else {
                _uiState.update { it.copy(messageSnackbar = "No se pudo eliminar ${node.name}.") }
            }
        }
    }

    fun uninstallApp(packageName: String) {
        telemetry.triggerUninstall(packageName)
    }

    fun openAccessibilitySettings() {
        telemetry.openAccessibilitySettings()
    }

    fun openStorageSettings() {
        telemetry.openStorageSettings()
    }

    fun prepareApkExport(app: InstalledAppInfo) {
        _uiState.update { it.copy(pendingApkExportApp = app) }
    }

    fun performApkExport(targetUri: Uri) {
        val app = _uiState.value.pendingApkExportApp ?: return
        _uiState.update { it.copy(pendingApkExportApp = null) }
        val source = app.sourceDir
        if (source == null) {
            _uiState.update { it.copy(messageSnackbar = "No se encontró el APK de ${app.label}.") }
            return
        }
        viewModelScope.launch {
            val result = ApkExporter.exportApk(appContext, source, targetUri)
            result.onSuccess { bytes ->
                _uiState.update {
                    it.copy(messageSnackbar = "APK exportado (${ByteFormatter.format(bytes)}): ${app.label}.apk")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(messageSnackbar = err.message ?: "Error al exportar APK.")
                }
            }
        }
    }

    fun clearPendingApkExport() {
        _uiState.update { it.copy(pendingApkExportApp = null) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(messageSnackbar = null) }
    }

    fun loadAutoStartApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAutoStart = true) }
            val remotePackages = withContext(Dispatchers.IO) {
                if (ShizukuBridge.isReady() && cleanerSettings.value.useShizukuAccess != CleanerSettings.CHOICE_DISABLED) {
                    ShizukuBridge.listPackages(appContext, includeSystem = true)
                } else emptyList()
            }
            val apps = maintenance.inspectAutoStartAndWakeLocks(remotePackages)
            _uiState.update { it.copy(autoStartApps = apps, isLoadingAutoStart = false) }
        }
    }

    fun verifyRootAccess() {
        if (_uiState.value.isVerifyingRoot) return
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingRoot = true) }
            val res = maintenance.verifyRootAccess()
            telemetry.setRootVerifiedCache(res.success)
            val caps = withContext(Dispatchers.IO) {
                telemetry.readCapabilities(shizukuUid = _uiState.value.capabilities.shizukuUid)
            }
            _uiState.update {
                it.copy(
                    isVerifyingRoot = false,
                    capabilities = caps,
                    lastCommandLog = CommandExecutionLog(
                        title = "Verificación de Root (su)",
                        command = "su -c id",
                        output = res.output,
                        executedDirectly = res.success
                    ),
                    messageSnackbar = if (res.success) "Root real verificado (UID 0)." else "Sin permiso Root real."
                )
            }
        }
    }

    fun trimAllAppCaches() {
        if (_uiState.value.isRunningCommand) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningCommand = true, activeCommandTitle = "Limpiar cachés (pm trim-caches)") }
            val caps = _uiState.value.capabilities
            val activeSettings = cleanerSettings.value
            val allowShizuku = caps.shizukuPermissionGranted && activeSettings.useShizukuAccess != CleanerSettings.CHOICE_DISABLED
            val allowRoot = caps.rootVerifiedGranted && activeSettings.useRootAccess != CleanerSettings.CHOICE_DISABLED
            val log = maintenance.trimAllAppCaches(allowShizuku, allowRoot)
            _uiState.update {
                it.copy(
                    isRunningCommand = false,
                    activeCommandTitle = "",
                    lastCommandLog = log,
                    messageSnackbar = if (log.executedDirectly) "Cachés de apps liberadas sin borrar tus datos." else log.output
                )
            }
        }
    }

    fun forceStopApp(packageName: String) {
        viewModelScope.launch {
            val caps = _uiState.value.capabilities
            val activeSettings = cleanerSettings.value
            val allowShizuku = caps.shizukuPermissionGranted && activeSettings.useShizukuAccess != CleanerSettings.CHOICE_DISABLED
            val allowRoot = caps.rootVerifiedGranted && activeSettings.useRootAccess != CleanerSettings.CHOICE_DISABLED
            val log = maintenance.forceStopApp(packageName, allowShizuku, allowRoot)
            _uiState.update {
                it.copy(
                    lastCommandLog = log,
                    messageSnackbar = if (log.executedDirectly) "App detenida: $packageName" else log.output
                )
            }
        }
    }

    fun toggleAppDisabled(app: InstalledAppInfo) {
        viewModelScope.launch {
            val caps = _uiState.value.capabilities
            val activeSettings = cleanerSettings.value
            val allowShizuku = caps.shizukuPermissionGranted && activeSettings.useShizukuAccess != CleanerSettings.CHOICE_DISABLED
            val allowRoot = caps.rootVerifiedGranted && activeSettings.useRootAccess != CleanerSettings.CHOICE_DISABLED
            val targetDisabled = !app.isDisabled
            val log = maintenance.setAppDisabled(app.packageName, targetDisabled, allowShizuku, allowRoot)
            if (log.executedDirectly) {
                loadInstalledApps()
            }
            _uiState.update {
                it.copy(
                    lastCommandLog = log,
                    messageSnackbar = when {
                        log.executedDirectly && targetDisabled -> "${app.label} congelada"
                        log.executedDirectly -> "${app.label} habilitada"
                        else -> log.output
                    }
                )
            }
        }
    }

    fun runArtDexopt(mode: String) {
        val (title, cmd) = when (mode) {
            "speed-profile" -> "ART Dexopt (speed-profile)" to "cmd package compile -m speed-profile -a"
            "speed" -> "ART Dexopt (speed total)" to "cmd package compile -m speed -a"
            else -> "ART bg-dexopt-job" to "cmd package bg-dexopt-job"
        }
        executeMaintenanceCommand(title, cmd)
    }

    fun runStorageTrim() {
        executeMaintenanceCommand("Trimming de almacenamiento (fstrim)", "sm fstrim && fstrim -v /data")
    }

    fun restrictWakeLock(packageName: String) {
        executeMaintenanceCommand(
            title = "Restringir WakeLock ($packageName)",
            command = "cmd appops set $packageName WAKE_LOCK ignore"
        )
    }

    private fun executeMaintenanceCommand(title: String, command: String) {
        if (_uiState.value.isRunningCommand) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningCommand = true, activeCommandTitle = title) }
            val caps = _uiState.value.capabilities
            val activeSettings = cleanerSettings.value
            val allowShizuku = caps.shizukuPermissionGranted &&
                activeSettings.useShizukuAccess != CleanerSettings.CHOICE_DISABLED
            val allowRoot = caps.rootVerifiedGranted &&
                activeSettings.useRootAccess != CleanerSettings.CHOICE_DISABLED
            val log = maintenance.runPrivilegedCommand(
                title = title,
                command = command,
                shizukuConnected = allowShizuku,
                hasRoot = allowRoot
            )
            _uiState.update {
                it.copy(
                    isRunningCommand = false,
                    activeCommandTitle = "",
                    lastCommandLog = log,
                    messageSnackbar = when {
                        log.executedDirectly -> "$title ejecutado"
                        allowShizuku || allowRoot -> "$title finalizó con aviso"
                        activeSettings.useShizukuAccess == CleanerSettings.CHOICE_DISABLED &&
                            activeSettings.useRootAccess == CleanerSettings.CHOICE_DISABLED ->
                            "Activa Shizuku o Root en Ajustes → Configuración"
                        else -> "Conecta Shizuku para ejecutarlo directamente"
                    }
                )
            }
        }
    }

    fun connectShizuku() {
        val caps = _uiState.value.capabilities
        when (ShizukuBridge.getConnectionState(caps.shizukuInstalled)) {
            ShizukuConnectionState.CONNECTED -> {
                _uiState.update { it.copy(messageSnackbar = "Shizuku ya está conectado y listo.") }
            }
            ShizukuConnectionState.RUNNING_NEEDS_PERMISSION -> {
                val requested = ShizukuBridge.requestPermission()
                if (!requested) {
                    _uiState.update { it.copy(messageSnackbar = "No se pudo solicitar permiso a Shizuku.") }
                }
            }
            ShizukuConnectionState.INSTALLED_STOPPED -> {
                ShizukuBridge.openShizukuApp(appContext)
                _uiState.update { it.copy(messageSnackbar = "Inicia el servicio dentro de Shizuku y vuelve aquí.") }
            }
            ShizukuConnectionState.NOT_INSTALLED -> {
                ShizukuBridge.openShizukuStore(appContext)
                _uiState.update { it.copy(messageSnackbar = "Instala Shizuku para activar la ejecución directa sin root.") }
            }
        }
    }

    fun dismissCommandLog() {
        _uiState.update { it.copy(lastCommandLog = null) }
    }

    fun runDatabaseVacuum() {
        if (_uiState.value.isVacuumingDb) return
        viewModelScope.launch {
            _uiState.update { it.copy(isVacuumingDb = true) }
            val result = maintenance.vacuumLocalDatabase()
            _uiState.update {
                it.copy(
                    isVacuumingDb = false,
                    lastVacuumResult = result,
                    messageSnackbar = "SQLite VACUUM completado · ${ByteFormatter.format(result.sizeAfterBytes)}"
                )
            }
        }
    }

    fun openNotificationListenerSettings() {
        telemetry.openNotificationListenerSettings()
    }

    fun openAppNotificationSettings(packageName: String) {
        telemetry.openAppNotificationSettings(packageName)
    }

    fun clearNotificationStats() {
        viewModelScope.launch {
            repo.clearNotificationStats()
            _uiState.update { it.copy(messageSnackbar = "Registro de notificaciones limpiado.") }
        }
    }
}
