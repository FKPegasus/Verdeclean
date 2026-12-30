package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.NotificationStatEntity
import com.example.data.model.AppSortOrder
import com.example.data.model.AutoStartWakeApp
import com.example.data.model.InstalledAppInfo
import com.example.data.model.StorageNode
import com.example.engine.ByteFormatter
import com.example.service.BatchCacheState
import com.example.ui.MainUiState
import com.example.ui.components.GuidedTourCard
import com.example.ui.components.SegmentedStorageBar
import com.example.ui.theme.BreezeTeal
import com.example.ui.theme.GlowMint
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SparkLime

/**
 * Pantalla unificada de Control del dispositivo:
 * - Espacio: Analizador de almacenamiento, RAM en vivo y optimización SQLite VACUUM.
 * - Apps: Control de aplicaciones, exportación APK, auto-inicio/WakeLocks y alertas de spam.
 * - Motor: Compilación ART Dexopt, fstrim y estado de Shizuku / Root / Accesibilidad.
 */
@Composable
fun ControlScreen(
    uiState: MainUiState,
    notificationStats: List<NotificationStatEntity>,
    initialSection: Int = 0,
    onRequestAddFolder: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit,
    onChangeSortOrder: (AppSortOrder) -> Unit,
    onOpenAppDetails: (String, Boolean) -> Unit,
    onExportApk: (InstalledAppInfo) -> Unit,
    onUninstallApp: (String) -> Unit,
    onRestrictWakeLock: (String) -> Unit,
    onReclaimRam: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onRunDexopt: (String) -> Unit,
    onRunFstrim: () -> Unit,
    onRunVacuum: () -> Unit,
    onDismissLog: () -> Unit,
    onConnectShizuku: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotifListenerSettings: () -> Unit,
    onOpenAppNotifSettings: (String) -> Unit,
    onClearNotifStats: () -> Unit,
    batchCacheState: BatchCacheState = BatchCacheState(),
    showGuidedTours: Boolean = false,
    onDismissTour: (String) -> Unit = {},
    onStartBatchCacheClean: (List<String>) -> Unit = {},
    onCancelBatchCacheClean: () -> Unit = {},
    onForceStopApp: (String) -> Unit = {},
    onToggleAppDisabled: (InstalledAppInfo) -> Unit = {},
    onTrimCaches: () -> Unit = {},
    onVerifyRoot: () -> Unit = {},
    onBrowseNode: (StorageNode) -> Unit = {},
    onBrowseBack: () -> Unit = {},
    onDeleteBrowserNode: (StorageNode) -> Unit = {}
) {
    var section by rememberSaveable(initialSection) { mutableIntStateOf(initialSection) }
    val sections = listOf("Espacio", "Apps", "Shizuku")
    val privilegedReady = uiState.capabilities.shizukuPermissionGranted || uiState.capabilities.rootVerifiedGranted

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "Control",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    sections.forEachIndexed { idx, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = sections.size),
                            onClick = { section = idx },
                            selected = section == idx,
                            modifier = Modifier.testTag("control_segment_$idx")
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }
            }

            if (showGuidedTours && "control" !in uiState.dismissedTours) {
                GuidedTourCard(
                    title = "Control real del dispositivo",
                    body = "Explora carpetas tocándolas en Espacio, ejecuta limpieza por lotes en Apps o usa Shizuku para pm trim-caches, force-stop y ART.",
                    onDismiss = { onDismissTour("control") },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                )
            }

            when (section) {
                0 -> ResourcesSection(
                    uiState = uiState,
                    onRequestAddFolder = onRequestAddFolder,
                    onOpenStorageSettings = onOpenStorageSettings,
                    onReclaimRam = onReclaimRam,
                    onRefreshTelemetry = onRefreshTelemetry,
                    onRunVacuum = onRunVacuum,
                    onBrowseNode = onBrowseNode,
                    onBrowseBack = onBrowseBack,
                    onDeleteBrowserNode = onDeleteBrowserNode
                )
                1 -> UnifiedAppsSection(
                    uiState = uiState,
                    notificationStats = notificationStats,
                    batchCacheState = batchCacheState,
                    privilegedReady = privilegedReady,
                    onSearchQueryChange = onSearchQueryChange,
                    onToggleSystemApps = onToggleSystemApps,
                    onChangeSortOrder = onChangeSortOrder,
                    onOpenAppDetails = onOpenAppDetails,
                    onExportApk = onExportApk,
                    onUninstallApp = onUninstallApp,
                    onRestrictWakeLock = onRestrictWakeLock,
                    onForceStopApp = onForceStopApp,
                    onToggleAppDisabled = onToggleAppDisabled,
                    onStartBatchCacheClean = onStartBatchCacheClean,
                    onCancelBatchCacheClean = onCancelBatchCacheClean,
                    onOpenNotifListenerSettings = onOpenNotifListenerSettings,
                    onOpenAppNotifSettings = onOpenAppNotifSettings,
                    onClearNotifStats = onClearNotifStats
                )
                else -> EngineSection(
                    uiState = uiState,
                    onRunDexopt = onRunDexopt,
                    onRunFstrim = onRunFstrim,
                    onTrimCaches = onTrimCaches,
                    onVerifyRoot = onVerifyRoot,
                    onDismissLog = onDismissLog,
                    onConnectShizuku = onConnectShizuku,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenNotifListenerSettings = onOpenNotifListenerSettings
                )
            }
        }
    }
}

@Composable
private fun ResourcesSection(
    uiState: MainUiState,
    onRequestAddFolder: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    onReclaimRam: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onRunVacuum: () -> Unit,
    onBrowseNode: (StorageNode) -> Unit,
    onBrowseBack: () -> Unit,
    onDeleteBrowserNode: (StorageNode) -> Unit
) {
    var nodeToDelete by remember { mutableStateOf<StorageNode?>(null) }
    val total = uiState.storage.totalBytes.coerceAtLeast(1L).toFloat()
    val appsFrac = (uiState.storage.appsEstimatedBytes.toFloat() / total).coerceIn(0f, 0.9f)
    val junkFrac = (uiState.totalCandidateBytes.toFloat() / total).coerceIn(0f, 0.4f)
    val animRam by animateFloatAsState(
        targetValue = uiState.ram.usedFraction,
        animationSpec = spring(0.75f, 180f),
        label = "ram_bar"
    )
    val ramColor = when {
        uiState.ram.isLowMemory || uiState.ram.usedFraction > 0.86f -> MaterialTheme.colorScheme.error
        uiState.ram.usedFraction > 0.70f -> Color(0xFFF59E0B)
        else -> BreezeTeal
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Storage Breakdown Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text("Almacenamiento interno", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${ByteFormatter.format(uiState.storage.usedBytes)} de ${ByteFormatter.format(uiState.storage.totalBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${(uiState.storage.usedFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    SegmentedStorageBar(
                        usedFraction = uiState.storage.usedFraction,
                        appsFraction = appsFrac,
                        junkFraction = junkFrac,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LegendDot(BreezeTeal, "APKs: ${ByteFormatter.format(uiState.storage.appsEstimatedBytes)}")
                        LegendDot(SparkLime, "Limpiable: ${ByteFormatter.format(uiState.totalCandidateBytes)}")
                        LegendDot(MaterialTheme.colorScheme.surfaceContainerHighest, "Libre: ${ByteFormatter.format(uiState.storage.availableBytes)}")
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRequestAddFolder,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("control_add_folder_button")
                        ) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analizar carpeta", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onOpenStorageSettings,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ajustes SO", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Live RAM Monitor Card (honest Android guidance)
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ramColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Memory, contentDescription = null, tint = ramColor, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Memoria RAM", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (uiState.ram.isLowMemory) "Presión alta" else "${ByteFormatter.format(uiState.ram.availableBytes)} disponibles",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ramColor
                                )
                            }
                        }
                        IconButton(onClick = onRefreshTelemetry) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Actualizar RAM")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { animRam },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50)),
                        color = ramColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${ByteFormatter.format(uiState.ram.usedBytes)} / ${ByteFormatter.format(uiState.ram.totalBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onReclaimRam,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ram_soft_reclaim_button")
                        ) {
                            Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Liberar ligero")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(14.dp).padding(top = 2.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "En Android moderno, cerrar procesos a la fuerza gasta más batería. VerdeClean realiza solo liberación segura de memoria.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Compact SQLite VACUUM card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Compress, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Base de datos SQLite", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = uiState.lastVacuumResult?.let {
                                    "${ByteFormatter.format(it.sizeBeforeBytes)} → ${ByteFormatter.format(it.sizeAfterBytes)}"
                                } ?: "Compacta y desfragmenta datos locales (VACUUM).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onRunVacuum,
                            enabled = !uiState.isVacuumingDb,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("control_vacuum_button")
                        ) {
                            Text(if (uiState.isVacuumingDb) "…" else "Compactar")
                        }
                    }
                    AnimatedVisibility(visible = uiState.isVacuumingDb) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Desfragmentando base de datos…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }

        // Largest folders & files with drill-down navigation
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (uiState.browserStack.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBrowseBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Subir carpeta")
                        }
                        Text(
                            text = uiState.browserStack.last().name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = "Elementos más pesados",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
        val activeNodes = if (uiState.browserStack.isNotEmpty()) uiState.browserChildren else uiState.storageNodes
        if (uiState.isLoadingBrowser) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
        } else if (activeNodes.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (uiState.browserStack.isNotEmpty()) "Carpeta vacía o sin permisos de lectura."
                        else "Vincula una carpeta con «Analizar carpeta» o inicia un escaneo desde Inicio para explorar archivos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            val maxSize = activeNodes.maxOfOrNull { it.sizeBytes }?.coerceAtLeast(1L) ?: 1L
            items(activeNodes, key = { it.id }) { node ->
                StorageNodeRow(
                    node = node,
                    maxSize = maxSize,
                    onClick = if (node.isDirectory) { { onBrowseNode(node) } } else null,
                    onDelete = { nodeToDelete = node }
                )
            }
        }
    }

    nodeToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { nodeToDelete = null },
            title = { Text("Eliminar elemento") },
            text = { Text("Se eliminará «${target.name}» (${ByteFormatter.format(target.sizeBytes)}) desde ${target.displayPath}.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteBrowserNode(target)
                    nodeToDelete = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { nodeToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun UnifiedAppsSection(
    uiState: MainUiState,
    notificationStats: List<NotificationStatEntity>,
    batchCacheState: BatchCacheState,
    privilegedReady: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit,
    onChangeSortOrder: (AppSortOrder) -> Unit,
    onOpenAppDetails: (String, Boolean) -> Unit,
    onExportApk: (InstalledAppInfo) -> Unit,
    onUninstallApp: (String) -> Unit,
    onRestrictWakeLock: (String) -> Unit,
    onForceStopApp: (String) -> Unit,
    onToggleAppDisabled: (InstalledAppInfo) -> Unit,
    onStartBatchCacheClean: (List<String>) -> Unit,
    onCancelBatchCacheClean: () -> Unit,
    onOpenNotifListenerSettings: () -> Unit,
    onOpenAppNotifSettings: (String) -> Unit,
    onClearNotifStats: () -> Unit
) {
    var filterMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Todas, 1 = Auto-inicio/WakeLock, 2 = Notificaciones
    val autoMap = remember(uiState.autoStartApps) { uiState.autoStartApps.associateBy { it.packageName } }
    val notifMap = remember(notificationStats) { notificationStats.associateBy { it.packageName } }

    val filteredApps = remember(
        uiState.installedApps,
        uiState.appSearchQuery,
        uiState.showSystemApps,
        uiState.appSortOrder,
        filterMode,
        autoMap,
        notifMap
    ) {
        val base = uiState.installedApps.filter { app ->
            val sysOk = uiState.showSystemApps || !app.isSystemApp
            val qOk = uiState.appSearchQuery.isBlank() ||
                app.label.contains(uiState.appSearchQuery, ignoreCase = true) ||
                app.packageName.contains(uiState.appSearchQuery, ignoreCase = true)
            val modeOk = when (filterMode) {
                1 -> autoMap.containsKey(app.packageName)
                2 -> notifMap.containsKey(app.packageName)
                else -> true
            }
            sysOk && qOk && modeOk
        }
        when (filterMode) {
            2 -> base.sortedByDescending { notifMap[it.packageName]?.countTotal ?: 0 }
            else -> when (uiState.appSortOrder) {
                AppSortOrder.SIZE_DESC -> base.sortedByDescending { it.apkSizeBytes }
                AppSortOrder.NAME_ASC -> base.sortedBy { it.label.lowercase() }
                AppSortOrder.RECENT_DESC -> base.sortedByDescending { it.lastUpdateTime }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = uiState.appSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Buscar app o paquete…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_control_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterMode == 0,
                    onClick = { filterMode = 0 },
                    label = { Text("Todas (${uiState.installedApps.count { uiState.showSystemApps || !it.isSystemApp }})") }
                )
                FilterChip(
                    selected = filterMode == 1,
                    onClick = { filterMode = 1 },
                    label = { Text("Auto-inicio (${uiState.autoStartApps.size})") }
                )
                FilterChip(
                    selected = filterMode == 2,
                    onClick = { filterMode = 2 },
                    label = { Text("Alertas (${notificationStats.size})") }
                )
            }
            if (filterMode == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppSortOrder.entries.forEach { sort ->
                        FilterChip(
                            selected = uiState.appSortOrder == sort,
                            onClick = { onChangeSortOrder(sort) },
                            label = { Text(sort.label) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Incluir sistema (${filteredApps.size})",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = uiState.showSystemApps,
                    onCheckedChange = onToggleSystemApps
                )
            }
            if (batchCacheState.isRunning) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Caché por lotes (${batchCacheState.completedCount}/${batchCacheState.totalCount})",
                                style = MaterialTheme.typography.labelLarge
                            )
                            batchCacheState.currentPackage?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        TextButton(onClick = onCancelBatchCacheClean) {
                            Text("Cancelar")
                        }
                    }
                }
            } else if (uiState.capabilities.accessibilityEnabled && filteredApps.isNotEmpty()) {
                FilledTonalButton(
                    onClick = { onStartBatchCacheClean(filteredApps.filter { !it.isSystemApp }.map { it.packageName }) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("batch_cache_clean_button")
                ) {
                    Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Limpiar caché por lotes (${filteredApps.count { !it.isSystemApp }})")
                }
            }
        }

        // Notification access helper banner when viewing Alertas tab
        if (filterMode == 2) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.capabilities.notificationListenerEnabled) "Detector activo (solo conteo)"
                                else "Activa el contador de alertas",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Nunca lee el contenido de tus mensajes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        if (notificationStats.isNotEmpty()) {
                            IconButton(onClick = onClearNotifStats) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = "Limpiar registro")
                            }
                        }
                        TextButton(onClick = onOpenNotifListenerSettings) {
                            Text(if (uiState.capabilities.notificationListenerEnabled) "Ajustes" else "Activar")
                        }
                    }
                }
            }
        }

        if (uiState.isLoadingApps) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (filteredApps.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (filterMode == 2) "Todavía no hay apps con alertas registradas."
                        else "No hay apps que coincidan con el filtro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                UnifiedAppCard(
                    app = app,
                    powerInfo = autoMap[app.packageName],
                    notifCount = notifMap[app.packageName]?.countTotal ?: 0,
                    accessibilityReady = uiState.capabilities.accessibilityEnabled,
                    privilegedReady = privilegedReady,
                    onClearCacheOrInfo = { onOpenAppDetails(app.packageName, uiState.capabilities.accessibilityEnabled) },
                    onExportApk = { onExportApk(app) },
                    onUninstall = { onUninstallApp(app.packageName) },
                    onRestrictWakeLock = { onRestrictWakeLock(app.packageName) },
                    onForceStop = { onForceStopApp(app.packageName) },
                    onToggleDisabled = { onToggleAppDisabled(app) },
                    onOpenNotifChannels = { onOpenAppNotifSettings(app.packageName) }
                )
            }
        }
    }
}

@Composable
private fun UnifiedAppCard(
    app: InstalledAppInfo,
    powerInfo: AutoStartWakeApp?,
    notifCount: Int,
    accessibilityReady: Boolean,
    privilegedReady: Boolean,
    onClearCacheOrInfo: () -> Unit,
    onExportApk: () -> Unit,
    onUninstall: () -> Unit,
    onRestrictWakeLock: () -> Unit,
    onForceStop: () -> Unit,
    onToggleDisabled: () -> Unit,
    onOpenNotifChannels: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = ByteFormatter.format(app.apkSizeBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Compact inline status chips (only when relevant)
            if (powerInfo != null || notifCount > 0 || app.isSystemApp || app.isDisabled) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (app.isDisabled) {
                        MiniBadge(text = "CONGELADA", bg = Color(0xFFE0E7FF), fg = Color(0xFF3730A3))
                    }
                    if (app.isSystemApp) {
                        MiniBadge(text = "SISTEMA", bg = MaterialTheme.colorScheme.surfaceContainerHigh, fg = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (powerInfo?.hasBootReceiver == true) {
                        MiniBadge(text = "AUTO-INICIO", bg = MaterialTheme.colorScheme.primaryContainer, fg = MaterialTheme.colorScheme.onPrimaryContainer, icon = Icons.Filled.PowerSettingsNew)
                    }
                    if (powerInfo?.hasWakeLock == true) {
                        MiniBadge(text = "WAKELOCK", bg = MaterialTheme.colorScheme.tertiaryContainer, fg = MaterialTheme.colorScheme.onTertiaryContainer, icon = Icons.Filled.BatteryAlert)
                    }
                    if (notifCount > 0) {
                        MiniBadge(text = "$notifCount ALERTAS", bg = Color(0xFFFEF3C7), fg = Color(0xFF92400E))
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (privilegedReady && !app.isSystemApp) {
                    TextButton(onClick = onForceStop) {
                        Text("Detener")
                    }
                    TextButton(onClick = onToggleDisabled) {
                        Text(if (app.isDisabled) "Activar" else "Congelar")
                    }
                }
                if (notifCount > 0) {
                    TextButton(onClick = onOpenNotifChannels) {
                        Text("Canales")
                    }
                }
                if (powerInfo?.hasWakeLock == true) {
                    TextButton(onClick = onRestrictWakeLock) {
                        Text("WakeLock")
                    }
                }
                TextButton(onClick = onClearCacheOrInfo) {
                    Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (accessibilityReady) "Caché" else "Info")
                }
                if (app.sourceDir != null) {
                    IconButton(onClick = onExportApk) {
                        Icon(Icons.Filled.Download, contentDescription = "Exportar APK", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                    }
                }
                if (!app.isSystemApp) {
                    IconButton(onClick = onUninstall) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Desinstalar", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineSection(
    uiState: MainUiState,
    onRunDexopt: (String) -> Unit,
    onRunFstrim: () -> Unit,
    onTrimCaches: () -> Unit,
    onVerifyRoot: () -> Unit,
    onDismissLog: () -> Unit,
    onConnectShizuku: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotifListenerSettings: () -> Unit
) {
    val context = LocalContext.current
    val caps = uiState.capabilities
    val shizukuStatusText = when {
        caps.shizukuPermissionGranted && caps.shizukuUid >= 0 -> "UserService activo (UID ${caps.shizukuUid})"
        caps.shizukuPermissionGranted -> "Conectado · UserService listo"
        caps.shizukuRunning -> "En ejecución · Falta permiso"
        caps.shizukuInstalled -> "Instalado · Sin iniciar"
        else -> "No instalado"
    }
    val shizukuButtonText = when {
        caps.shizukuPermissionGranted -> "Listo"
        caps.shizukuRunning -> "Conectar"
        caps.shizukuInstalled -> "Abrir"
        else -> "Instalar"
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Shizuku Connection Card FIRST so users immediately find and connect it
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (caps.shizukuPermissionGranted) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusProbeRow(
                            icon = Icons.Filled.Terminal,
                            title = "Shizuku",
                            active = caps.shizukuPermissionGranted,
                            status = shizukuStatusText,
                            modifier = Modifier.weight(1f)
                        )
                        if (caps.shizukuPermissionGranted) {
                            TextButton(
                                onClick = onConnectShizuku,
                                modifier = Modifier.testTag("engine_connect_shizuku_button")
                            ) { Text(shizukuButtonText) }
                        } else {
                            Button(
                                onClick = onConnectShizuku,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("engine_connect_shizuku_button")
                            ) { Text(shizukuButtonText) }
                        }
                    }
                    Text(
                        text = "Conecta Shizuku para ejecutar ART Dexopt, fstrim y restricciones de WakeLock directamente con un solo toque, sin root y sin copiar comandos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Command console (appears after running any action)
        item {
            AnimatedVisibility(visible = uiState.lastCommandLog != null) {
                uiState.lastCommandLog?.let { log ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A2419)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.Terminal, contentDescription = null, tint = SparkLime, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(log.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { copyCommand(context, log.command) }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copiar comando", tint = SparkLime, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = onDismissLog) {
                                    Icon(Icons.Filled.Close, contentDescription = "Cerrar", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF133A29), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "$ ${log.command}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMono,
                                    color = SparkLime,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(log.output, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD5F5E3))
                        }
                    }
                }
            }
        }

        // Optimization Actions Card (ART Dexopt + fstrim)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Acciones con Shizuku o Root", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    caps.shizukuPermissionGranted -> "Listo para ejecutar con Shizuku"
                                    caps.rootBinaryFound -> "Listo para ejecutar con Root"
                                    else -> "Requiere conectar Shizuku o tener Root"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState.isRunningCommand) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = uiState.activeCommandTitle.ifBlank { "Ejecutando acción…" },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Esperando respuesta del sistema",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRunDexopt("bg-dexopt-job") },
                            enabled = !uiState.isRunningCommand,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("engine_dexopt_bg_button")
                        ) {
                            Text("bg-dexopt", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { onRunDexopt("speed-profile") },
                            enabled = !uiState.isRunningCommand,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("speed-profile", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onRunDexopt("speed") },
                            enabled = !uiState.isRunningCommand,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("engine_dexopt_speed_button")
                        ) {
                            Text("speed", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Limpiar cachés (pm trim-caches)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Libera caché global de apps sin borrar datos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = onTrimCaches,
                            enabled = !uiState.isRunningCommand,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("engine_trim_caches_button")
                        ) {
                            Text("Limpiar")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Storage, contentDescription = null, tint = BreezeTeal, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Trimming de flash (fstrim)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Mantiene veloz la memoria UFS/eMMC",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onRunFstrim,
                            enabled = !uiState.isRunningCommand,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("engine_fstrim_button")
                        ) {
                            Text("Ejecutar")
                        }
                    }
                }
            }
        }

        // Other System Capabilities & Services
        item {
            Text("Otros permisos opcionales", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
        }
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusProbeRow(
                            icon = Icons.Filled.Security,
                            title = "Root (su)",
                            active = uiState.capabilities.rootVerifiedGranted,
                            status = when {
                                uiState.capabilities.rootVerifiedGranted -> "Verificado (UID 0)"
                                uiState.capabilities.rootBinaryFound -> "Binario detectado · Sin verificar"
                                else -> "Sin root"
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.capabilities.rootBinaryFound) {
                            TextButton(
                                onClick = onVerifyRoot,
                                enabled = !uiState.isVerifyingRoot,
                                modifier = Modifier.testTag("engine_verify_root_button")
                            ) {
                                Text(if (uiState.isVerifyingRoot) "…" else "Verificar")
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusProbeRow(
                            icon = Icons.Filled.AccessibilityNew,
                            title = "Accesibilidad (caché)",
                            active = uiState.capabilities.accessibilityEnabled,
                            status = if (uiState.capabilities.accessibilityEnabled) "Activo" else "Opcional",
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenAccessibilitySettings) {
                            Text(if (uiState.capabilities.accessibilityEnabled) "Ver" else "Activar")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusProbeRow(
                            icon = Icons.Filled.NotificationsOff,
                            title = "Detector de alertas",
                            active = uiState.capabilities.notificationListenerEnabled,
                            status = if (uiState.capabilities.notificationListenerEnabled) "Activo" else "Opcional",
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenNotifListenerSettings) {
                            Text(if (uiState.capabilities.notificationListenerEnabled) "Ver" else "Activar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageNodeRow(
    node: StorageNode,
    maxSize: Long,
    onClick: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val ratio = (node.sizeBytes.toFloat() / maxSize.toFloat()).coerceIn(0.02f, 1f)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (node.isDirectory) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.secondaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (node.isDirectory) Icons.Filled.Folder else Icons.Filled.InsertDriveFile,
                        contentDescription = null,
                        tint = if (node.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(node.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (node.isDirectory) "${node.childCount} elem. · ${node.displayPath}" else node.displayPath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(ByteFormatter.format(node.sizeBytes), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (onDelete != null && !node.displayPath.endsWith("Android/data") && !node.displayPath.endsWith("Android/obb")) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Eliminar ${node.name}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (node.isDirectory) MaterialTheme.colorScheme.primary else BreezeTeal,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        }
    }
}

@Composable
private fun StatusProbeRow(
    icon: ImageVector,
    title: String,
    active: Boolean,
    status: String,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) GlowMint.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MiniBadge(text: String, bg: Color, fg: Color, icon: ImageVector? = null) {
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(11.dp), tint = fg)
                Spacer(Modifier.width(3.dp))
            }
            Text(text, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun copyCommand(context: Context, command: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("VerdeClean comando", command))
    Toast.makeText(context, "Comando copiado para Shizuku / ADB", Toast.LENGTH_SHORT).show()
}
