package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppTab
import com.example.engine.ByteFormatter
import com.example.ui.VerdeCleanViewModel
import com.example.ui.screens.CleanerScreen
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupWizardScreen
import com.example.ui.theme.CancelFabBlue
import com.example.ui.theme.CancelFabInk
import com.example.ui.theme.DeleteCrimson
import com.example.ui.theme.DeleteCrimsonOn
import com.example.ui.theme.GlowMint
import com.example.ui.theme.GlowMintDarkInk
import com.example.ui.theme.VerdeCleanTheme

class MainActivity : ComponentActivity() {
    private val viewModel: VerdeCleanViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.example.service.NotificationHelper.ensureChannel(this)
        setContent {
            VerdeCleanTheme {
                VerdeCleanApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshTelemetry()
    }
}

@Composable
fun VerdeCleanApp(viewModel: VerdeCleanViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val cleanerSettings by viewModel.cleanerSettings.collectAsStateWithLifecycle()
    val exclusions by viewModel.exclusions.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val totalReclaimedEver by viewModel.totalReclaimedEver.collectAsStateWithLifecycle()
    val schedule by viewModel.scheduleConfig.collectAsStateWithLifecycle()
    val notificationStats by viewModel.notificationStats.collectAsStateWithLifecycle()
    val batchCacheState by viewModel.batchCacheState.collectAsStateWithLifecycle()

    var controlInitialSection by remember { mutableIntStateOf(0) }
    var wizardVisibleOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var wizardInitialStep by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    val showSetupWizard = settingsLoaded && (wizardVisibleOverride ?: !cleanerSettings.setupCompleted)

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onSafFolderGranted(uri)
        }
    }

    val apkExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        if (uri != null) {
            viewModel.performApkExport(uri)
        } else {
            viewModel.clearPendingApkExport()
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUri(uri)
        }
    }

    LaunchedEffect(uiState.messageSnackbar) {
        val msg = uiState.messageSnackbar
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    if (!settingsLoaded) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {}
        return
    }

    if (showSetupWizard) {
        SetupWizardScreen(
            settings = cleanerSettings,
            capabilities = uiState.capabilities,
            initialStep = wizardInitialStep,
            onUpdateSettings = { viewModel.updateCleanerSettings(it) },
            onConnectShizuku = { viewModel.connectShizuku() },
            onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
            onComplete = { wizardVisibleOverride = false },
            onDismissIncomplete = { wizardVisibleOverride = false }
        )
        return
    }

    BackHandler(enabled = uiState.selectedTab != AppTab.HOME) {
        viewModel.selectTab(AppTab.HOME)
    }

    // Shared confirmation dialog when deleting directly from Home cards or the red center FAB
    if (uiState.showConfirmDeleteDialog && uiState.selectedTab != AppTab.CLEANER) {
        val items = uiState.pendingDeleteItems
        val categoryLabel = uiState.pendingDeleteCategory?.label ?: "todas las categorías seleccionadas"
        AlertDialog(
            onDismissRequest = { viewModel.dismissConfirmDelete() },
            title = { Text("Confirmar limpieza") },
            text = {
                Text(
                    "Se eliminarán ${items.size} elemento(s) de $categoryLabel (${ByteFormatter.format(uiState.pendingDeleteBytes)}). Esta acción no se puede deshacer."
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmDeleteSelected() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeleteCrimson,
                        contentColor = DeleteCrimsonOn
                    ),
                    modifier = Modifier.testTag("home_confirm_delete_button")
                ) {
                    Text("Borrar")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissConfirmDelete() }) {
                    Text("Cancelar")
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    val deletableSelectedCount = uiState.candidates.count { it.isSelected && !it.isOriginalInGroup }
                    CalmBottomBarWithMintFab(
                        selectedTab = uiState.selectedTab,
                        activeTasksCount = uiState.activeTasksCount,
                        queuedTasksCount = uiState.queuedTasksCount,
                        candidatesCount = deletableSelectedCount,
                        candidatesBytes = uiState.reclaimableBytes,
                        onBackHome = { viewModel.selectTab(AppTab.HOME) },
                        onOpenCleaner = { viewModel.openCleanerWithFilter(null) },
                        onOpenControl = {
                            controlInitialSection = 0
                            viewModel.selectTab(AppTab.CONTROL)
                        },
                        onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                        onFabClick = {
                            when {
                                uiState.activeTasksCount > 0 -> viewModel.cancelAllScans()
                                deletableSelectedCount > 0 -> viewModel.requestConfirmDelete()
                                else -> viewModel.startScan(navigateToCleaner = false)
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                        AppTab.entries.forEach { tab ->
                            val selected = uiState.selectedTab == tab
                            val count = if (tab == AppTab.CLEANER) uiState.candidates.size else 0
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == AppTab.CONTROL) controlInitialSection = 0
                                    viewModel.selectTab(tab)
                                },
                                icon = { NavTabIcon(tab = tab, selected = selected, badgeCount = count) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Crossfade(
                        targetState = uiState.selectedTab,
                        animationSpec = tween(220),
                        label = "tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                uiState = uiState,
                                cleanerSettings = cleanerSettings,
                                history = history,
                                totalReclaimedEver = totalReclaimedEver,
                                onContinueSetup = {
                                    wizardInitialStep = if (cleanerSettings.privacyAccepted) 2 else 0
                                    wizardVisibleOverride = true
                                },
                                onDismissSetupBanner = { viewModel.dismissSetupBanner() },
                                onScanCategory = { viewModel.scanCategory(it) },
                                onCancelCategoryScan = { viewModel.cancelCategoryScan(it) },
                                onDismissCategoryResult = { viewModel.dismissCategoryResult(it) },
                                onDeleteCategory = { viewModel.requestDeleteCategory(it) },
                                onOpenCategory = { viewModel.openCleanerWithFilter(it) },
                                onOpenControlSection = { section ->
                                    controlInitialSection = section
                                    viewModel.selectTab(AppTab.CONTROL)
                                },
                                onConnectShizuku = { viewModel.connectShizuku() },
                                onOpenTab = { viewModel.selectTab(it) },
                                onDismissCleanBanner = { viewModel.dismissCleanBanner() }
                            )

                            AppTab.CLEANER -> CleanerScreen(
                                uiState = uiState,
                                onSelectFilter = { viewModel.setCleanerFilter(it) },
                                onToggleCandidate = { viewModel.toggleCandidate(it) },
                                onSetAllVisible = { viewModel.setAllVisibleSelected(it) },
                                onSmartDuplicateKeep = { viewModel.applySmartDuplicateSelection(it) },
                                onProtectCandidate = { viewModel.protectCandidate(it) },
                                onRequestDelete = { viewModel.requestConfirmDelete() },
                                onConfirmDelete = { viewModel.confirmDeleteSelected() },
                                onDismissDeleteDialog = { viewModel.dismissConfirmDelete() },
                                onRescan = { viewModel.startScan(navigateToCleaner = false) },
                                showGuidedTours = cleanerSettings.showGuidedTours,
                                onDismissTour = { viewModel.dismissTour(it) }
                            )

                            AppTab.CONTROL -> ControlScreen(
                                uiState = uiState,
                                notificationStats = notificationStats,
                                initialSection = controlInitialSection,
                                onRequestAddFolder = { folderPickerLauncher.launch(null) },
                                onOpenStorageSettings = { viewModel.openStorageSettings() },
                                onSearchQueryChange = { viewModel.setAppSearchQuery(it) },
                                onToggleSystemApps = { viewModel.setShowSystemApps(it) },
                                onChangeSortOrder = { viewModel.setAppSortOrder(it) },
                                onOpenAppDetails = { pkg, arm -> viewModel.openAppDetails(pkg, arm) },
                                onExportApk = { app ->
                                    viewModel.prepareApkExport(app)
                                    val safeName = app.label.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                    apkExportLauncher.launch("${safeName}.apk")
                                },
                                onUninstallApp = { viewModel.uninstallApp(it) },
                                onRestrictWakeLock = { viewModel.restrictWakeLock(it) },
                                onReclaimRam = { viewModel.reclaimRamSoft() },
                                onRefreshTelemetry = { viewModel.refreshTelemetry() },
                                onRunDexopt = { viewModel.runArtDexopt(it) },
                                onRunFstrim = { viewModel.runStorageTrim() },
                                onRunVacuum = { viewModel.runDatabaseVacuum() },
                                onDismissLog = { viewModel.dismissCommandLog() },
                                onConnectShizuku = { viewModel.connectShizuku() },
                                onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                                onOpenNotifListenerSettings = { viewModel.openNotificationListenerSettings() },
                                onOpenAppNotifSettings = { viewModel.openAppNotificationSettings(it) },
                                onClearNotifStats = { viewModel.clearNotificationStats() },
                                batchCacheState = batchCacheState,
                                showGuidedTours = cleanerSettings.showGuidedTours,
                                onDismissTour = { viewModel.dismissTour(it) },
                                onStartBatchCacheClean = { viewModel.startBatchCacheClean(it) },
                                onCancelBatchCacheClean = { viewModel.cancelBatchCacheClean() },
                                onForceStopApp = { viewModel.forceStopApp(it) },
                                onToggleAppDisabled = { viewModel.toggleAppDisabled(it) },
                                onTrimCaches = { viewModel.trimAllAppCaches() },
                                onVerifyRoot = { viewModel.verifyRootAccess() },
                                onBrowseNode = { viewModel.browseStorageNode(it) },
                                onBrowseBack = { viewModel.navigateStorageBrowserBack() },
                                onDeleteBrowserNode = { viewModel.deleteStorageBrowserNode(it) }
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                cleanerSettings = cleanerSettings,
                                exclusions = exclusions,
                                history = history,
                                schedule = schedule,
                                onUpdateCleanerSettings = { viewModel.updateCleanerSettings(it) },
                                onResetCleanerSettings = { viewModel.resetCleanerSettings() },
                                onAddExclusion = { p, l -> viewModel.addExclusion(p, l) },
                                onToggleExclusion = { viewModel.toggleExclusion(it) },
                                onDeleteExclusion = { viewModel.deleteExclusion(it) },
                                onUpdateSchedule = { viewModel.updateSchedule(it) },
                                onRequestAddFolder = { folderPickerLauncher.launch(null) },
                                onRevokeFolder = { viewModel.revokeSafFolder(it) },
                                onClearHistory = { viewModel.clearHistory() },
                                onExportBackup = { backupExportLauncher.launch("verdeclean_backup.json") },
                                onImportBackup = { backupImportLauncher.launch(arrayOf("application/json", "text/*")) },
                                onOpenSetupWizard = {
                                    wizardInitialStep = if (cleanerSettings.privacyAccepted) 2 else 0
                                    wizardVisibleOverride = true
                                },
                                onOpenControlSection = { section ->
                                    controlInitialSection = section
                                    viewModel.selectTab(AppTab.CONTROL)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class BottomBarMode { IDLE, SCANNING, HAS_RESULTS }

@Composable
private fun CalmBottomBarWithMintFab(
    selectedTab: AppTab,
    activeTasksCount: Int,
    queuedTasksCount: Int,
    candidatesCount: Int,
    candidatesBytes: Long,
    onBackHome: () -> Unit,
    onOpenCleaner: () -> Unit,
    onOpenControl: () -> Unit,
    onOpenSettings: () -> Unit,
    onFabClick: () -> Unit
) {
    val mode = when {
        activeTasksCount > 0 -> BottomBarMode.SCANNING
        candidatesCount > 0 -> BottomBarMode.HAS_RESULTS
        else -> BottomBarMode.IDLE
    }

    val fabColor by animateColorAsState(
        targetValue = when (mode) {
            BottomBarMode.SCANNING -> CancelFabBlue
            BottomBarMode.HAS_RESULTS -> DeleteCrimson
            BottomBarMode.IDLE -> GlowMint
        },
        animationSpec = tween(220),
        label = "fab_color"
    )
    val fabIconColor by animateColorAsState(
        targetValue = when (mode) {
            BottomBarMode.SCANNING -> CancelFabInk
            BottomBarMode.HAS_RESULTS -> DeleteCrimsonOn
            BottomBarMode.IDLE -> GlowMintDarkInk
        },
        animationSpec = tween(220),
        label = "fab_icon_color"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left dynamic status / pill / back button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            when {
                                selectedTab != AppTab.HOME -> onBackHome()
                                mode == BottomBarMode.HAS_RESULTS -> onOpenCleaner()
                                else -> Unit
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("bottom_status_action"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (selectedTab != AppTab.HOME) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver a Inicio",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Inicio",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        AnimatedContent(
                            targetState = mode,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                            label = "bottom_left_mode"
                        ) { barMode ->
                            when (barMode) {
                                BottomBarMode.SCANNING -> {
                                    Column {
                                        Text(
                                            text = if (activeTasksCount == 1) "1 tarea activa" else "$activeTasksCount tareas activas",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (queuedTasksCount == 1) "1 tarea en cola" else "$queuedTasksCount tareas en cola",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                BottomBarMode.HAS_RESULTS -> {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = GlowMint
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = null,
                                                tint = GlowMintDarkInk,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = ByteFormatter.format(candidatesBytes),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = GlowMintDarkInk,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                BottomBarMode.IDLE -> {
                                    Text(
                                        text = "Listo para escanear",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Spacer reserving room for centered floating FAB
                Spacer(Modifier.width(76.dp))

                // Right: Control & Settings icons
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenControl,
                        modifier = Modifier.testTag("nav_tab_control")
                    ) {
                        Icon(
                            imageVector = if (selectedTab == AppTab.CONTROL) Icons.Filled.Tune else Icons.Outlined.Tune,
                            contentDescription = "Control",
                            tint = if (selectedTab == AppTab.CONTROL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("nav_tab_settings")
                    ) {
                        Icon(
                            imageVector = if (selectedTab == AppTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                            contentDescription = "Ajustes",
                            tint = if (selectedTab == AppTab.SETTINGS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Dynamic centered rounded-square FAB:
        // Idle -> Mint scan | Scanning -> Soft sky-blue cancel X | Results -> Crimson delete sweep
        FloatingActionButton(
            onClick = onFabClick,
            shape = RoundedCornerShape(18.dp),
            containerColor = fabColor,
            contentColor = fabIconColor,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 6.dp,
                pressedElevation = 10.dp
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-24).dp)
                .size(62.dp)
                .testTag("bottom_center_scan_fab")
        ) {
            AnimatedContent(
                targetState = mode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "fab_icon_mode"
            ) { barMode ->
                when (barMode) {
                    BottomBarMode.SCANNING -> {
                        Icon(
                            imageVector = Icons.Rounded.Cancel,
                            contentDescription = "Cancelar escaneo",
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    BottomBarMode.HAS_RESULTS -> {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Borrar elementos encontrados",
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    BottomBarMode.IDLE -> {
                        Icon(
                            imageVector = Icons.Filled.CleaningServices,
                            contentDescription = "Escanear todo",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavTabIcon(tab: AppTab, selected: Boolean, badgeCount: Int) {
    val icon = when (tab) {
        AppTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        AppTab.CLEANER -> if (selected) Icons.Filled.CleaningServices else Icons.Outlined.CleaningServices
        AppTab.CONTROL -> if (selected) Icons.Filled.Tune else Icons.Outlined.Tune
        AppTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }
    if (badgeCount > 0) {
        BadgedBox(badge = { Badge { Text(if (badgeCount > 99) "99+" else "$badgeCount") } }) {
            Icon(icon, contentDescription = tab.label)
        }
    } else {
        Icon(icon, contentDescription = tab.label)
    }
}
