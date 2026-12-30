package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.CleanHistoryEntity
import com.example.data.local.CleanerSettings
import com.example.data.local.ExclusionEntity
import com.example.data.local.ScheduleConfigEntity
import com.example.engine.ByteFormatter
import com.example.ui.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsRoute {
    HUB,
    CORPSE,
    SYSTEM,
    APP_MEDIA,
    DUPLICATE,
    GENERAL,
    FOLDERS,
    EXCLUSIONS,
    HISTORY,
    SCHEDULER,
    BACKUP,
    ABOUT
}

/**
 * Pantalla de Ajustes organizada en categorías claras:
 * Herramientas (filtros reales por módulo), Dispositivo (exclusiones, historial, programador,
 * carpetas vinculadas y copia de seguridad) y Otros (información local de VerdeClean).
 */
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    cleanerSettings: CleanerSettings,
    exclusions: List<ExclusionEntity>,
    history: List<CleanHistoryEntity>,
    schedule: ScheduleConfigEntity?,
    onUpdateCleanerSettings: ((CleanerSettings) -> CleanerSettings) -> Unit,
    onResetCleanerSettings: () -> Unit,
    onAddExclusion: (String, String) -> Unit,
    onToggleExclusion: (ExclusionEntity) -> Unit,
    onDeleteExclusion: (ExclusionEntity) -> Unit,
    onUpdateSchedule: (ScheduleConfigEntity) -> Unit,
    onRequestAddFolder: () -> Unit,
    onRevokeFolder: (String) -> Unit,
    onClearHistory: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenSetupWizard: () -> Unit,
    onOpenControlSection: (Int) -> Unit
) {
    var route by rememberSaveable { mutableStateOf(SettingsRoute.HUB) }
    val effectiveHasRoot = uiState.capabilities.rootBinaryFound &&
        cleanerSettings.useRootAccess != CleanerSettings.CHOICE_DISABLED

    BackHandler(enabled = route != SettingsRoute.HUB) {
        route = SettingsRoute.HUB
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            AnimatedContent(
                targetState = route,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "settings_route"
            ) { current ->
                when (current) {
                    SettingsRoute.HUB -> SettingsHub(
                        uiState = uiState,
                        setupCompleted = cleanerSettings.setupCompleted,
                        exclusionsCount = exclusions.size,
                        historyCount = history.size,
                        onNavigate = { route = it },
                        onOpenSetupWizard = onOpenSetupWizard,
                        onOpenControlSection = onOpenControlSection
                    )

                    SettingsRoute.CORPSE -> CorpseSettingsSubScreen(
                        settings = cleanerSettings,
                        hasRoot = effectiveHasRoot,
                        onUpdate = onUpdateCleanerSettings,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.SYSTEM -> SystemCleanerSettingsSubScreen(
                        settings = cleanerSettings,
                        hasRoot = effectiveHasRoot,
                        onUpdate = onUpdateCleanerSettings,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.APP_MEDIA -> AppCleanerSettingsSubScreen(
                        settings = cleanerSettings,
                        hasRoot = effectiveHasRoot,
                        hasShizuku = uiState.capabilities.shizukuPermissionGranted &&
                            cleanerSettings.useShizukuAccess != CleanerSettings.CHOICE_DISABLED,
                        onUpdate = onUpdateCleanerSettings,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.DUPLICATE -> DeduplicatorSettingsSubScreen(
                        settings = cleanerSettings,
                        onUpdate = onUpdateCleanerSettings,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.GENERAL -> GeneralSettingsSubScreen(
                        settings = cleanerSettings,
                        onUpdate = onUpdateCleanerSettings,
                        onResetAll = onResetCleanerSettings,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.FOLDERS -> FoldersSubScreen(
                        uiState = uiState,
                        onRequestAddFolder = onRequestAddFolder,
                        onRevokeFolder = onRevokeFolder,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.EXCLUSIONS -> ExclusionsSubScreen(
                        exclusions = exclusions,
                        onAddExclusion = onAddExclusion,
                        onToggleExclusion = onToggleExclusion,
                        onDeleteExclusion = onDeleteExclusion,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.HISTORY -> HistorySubScreen(
                        history = history,
                        onClearHistory = onClearHistory,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.SCHEDULER -> SchedulerSubScreen(
                        isJobScheduled = uiState.isJobScheduled,
                        schedule = schedule,
                        onUpdateSchedule = onUpdateSchedule,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.BACKUP -> BackupRestoreSubScreen(
                        exclusionsCount = exclusions.size,
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup,
                        onBack = { route = SettingsRoute.HUB }
                    )

                    SettingsRoute.ABOUT -> AboutSettingsSubScreen(
                        onBack = { route = SettingsRoute.HUB }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsHub(
    uiState: MainUiState,
    setupCompleted: Boolean,
    exclusionsCount: Int,
    historyCount: Int,
    onNavigate: (SettingsRoute) -> Unit,
    onOpenSetupWizard: () -> Unit,
    onOpenControlSection: (Int) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(top = 14.dp, bottom = 116.dp)
    ) {
        item(key = "hub_title") {
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        // Herramientas
        item(key = "hub_h_tools") { SettingsSectionHeader("Herramientas") }
        item(key = "hub_corpse") {
            SettingsNavRow(
                icon = Icons.Outlined.FolderOff,
                title = "Buscador de cadáveres",
                subtitle = "Ajustar filtros de escaneo y niveles de riesgo.",
                onClick = { onNavigate(SettingsRoute.CORPSE) },
                testTag = "settings_nav_corpse"
            )
        }
        item(key = "hub_system") {
            SettingsNavRow(
                icon = Icons.Outlined.CleaningServices,
                title = "Limpiador de Sistema",
                subtitle = "Datos superfluos que no pertenecen a ninguna aplicación específica.",
                onClick = { onNavigate(SettingsRoute.SYSTEM) },
                testTag = "settings_nav_system"
            )
        }
        item(key = "hub_appmedia") {
            SettingsNavRow(
                icon = Icons.Outlined.PhotoLibrary,
                title = "Limpiador de Aplicaciones y Multimedia",
                subtitle = "Caché, tamaño mínimo, antigüedad y apps de mensajería.",
                onClick = { onNavigate(SettingsRoute.APP_MEDIA) },
                testTag = "settings_nav_appmedia"
            )
        }
        item(key = "hub_dup") {
            SettingsNavRow(
                icon = Icons.Outlined.ContentCopy,
                title = "Deduplicador",
                subtitle = "Criterios para encontrar copias duplicadas por título y huella.",
                onClick = { onNavigate(SettingsRoute.DUPLICATE) },
                testTag = "settings_nav_duplicate"
            )
        }
        item(key = "hub_apps") {
            SettingsNavRow(
                icon = Icons.Outlined.GridView,
                title = "Control de Aplicaciones",
                subtitle = "Aplicaciones instaladas, exportación APK y auto-inicio.",
                onClick = { onOpenControlSection(1) },
                testTag = "settings_nav_apps"
            )
        }
        item(key = "hub_storage") {
            SettingsNavRow(
                icon = Icons.Outlined.DataUsage,
                title = "Analizador de Almacenamiento",
                subtitle = "Descubre qué está ocupando espacio en tu dispositivo.",
                onClick = { onOpenControlSection(0) },
                testTag = "settings_nav_storage"
            )
        }

        // Dispositivo
        item(key = "hub_h_device") { SettingsSectionHeader("Dispositivo") }
        item(key = "hub_setup") {
            SettingsNavRow(
                icon = Icons.Outlined.SettingsSuggest,
                title = "Configuración",
                subtitle = if (setupCompleted) "Revisar permisos de notificaciones, Shizuku, root y accesibilidad."
                else "Incompleta · Pulsa para terminar de configurar permisos.",
                onClick = onOpenSetupWizard,
                testTag = "settings_nav_setup"
            )
        }
        item(key = "hub_general") {
            SettingsNavRow(
                icon = Icons.Outlined.Settings,
                title = "General",
                subtitle = "Confirmación de borrado y preferencias que afectan toda la app.",
                onClick = { onNavigate(SettingsRoute.GENERAL) },
                testTag = "settings_nav_general"
            )
        }
        item(key = "hub_folders") {
            SettingsNavRow(
                icon = Icons.Outlined.Folder,
                title = "Carpetas vinculadas",
                subtitle = if (uiState.capabilities.safFolders.isEmpty()) "Añadir carpetas para análisis profundo."
                else "${uiState.capabilities.safFolders.size} carpeta(s) vinculada(s).",
                onClick = { onNavigate(SettingsRoute.FOLDERS) },
                testTag = "settings_nav_folders"
            )
        }
        item(key = "hub_excl") {
            SettingsNavRow(
                icon = Icons.Outlined.Shield,
                title = "Gestor de exclusiones",
                subtitle = "Gestionar rutas protegidas ($exclusionsCount activas o guardadas).",
                onClick = { onNavigate(SettingsRoute.EXCLUSIONS) },
                testTag = "settings_nav_exclusions"
            )
        }
        item(key = "hub_hist") {
            SettingsNavRow(
                icon = Icons.Outlined.History,
                title = "Historial",
                subtitle = if (historyCount == 0) "Estadísticas y registros de limpieza de VerdeClean."
                else "$historyCount registro(s) de limpieza guardados.",
                onClick = { onNavigate(SettingsRoute.HISTORY) },
                testTag = "settings_nav_history"
            )
        }
        item(key = "hub_sched") {
            SettingsNavRow(
                icon = Icons.Outlined.Schedule,
                title = "Programador",
                subtitle = if (uiState.isJobScheduled) "Limpieza automática activa." else "Configura limpiezas automáticas en segundo plano.",
                onClick = { onNavigate(SettingsRoute.SCHEDULER) },
                testTag = "settings_nav_scheduler"
            )
        }
        item(key = "hub_backup") {
            SettingsNavRow(
                icon = Icons.Outlined.Backup,
                title = "Copia de seguridad y restauración",
                subtitle = "Guarda tu configuración y exclusiones en un archivo o restáuralos.",
                onClick = { onNavigate(SettingsRoute.BACKUP) },
                testTag = "settings_nav_backup"
            )
        }

        // Otros
        item(key = "hub_h_other") { SettingsSectionHeader("Otros") }
        item(key = "hub_about") {
            SettingsNavRow(
                icon = Icons.Outlined.Info,
                title = "Acerca de VerdeClean",
                subtitle = "Versión 1.0 · 100% local y sin publicidad.",
                onClick = { onNavigate(SettingsRoute.ABOUT) },
                testTag = "settings_nav_about"
            )
        }
    }
}

@Composable
private fun FoldersSubScreen(
    uiState: MainUiState,
    onRequestAddFolder: () -> Unit,
    onRevokeFolder: (String) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Carpetas vinculadas", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "folders_add") {
                Button(
                    onClick = onRequestAddFolder,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("settings_add_saf_button")
                ) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Añadir carpeta")
                }
            }
            if (uiState.capabilities.safFolders.isEmpty()) {
                item(key = "folders_empty") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sin carpetas externas vinculadas. Añade Descargas, Documentos u otras carpetas para un análisis profundo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.capabilities.safFolders, key = { "saf_${it.uriString}" }) { folder ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(folder.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRevokeFolder(folder.uriString) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Quitar carpeta", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExclusionsSubScreen(
    exclusions: List<ExclusionEntity>,
    onAddExclusion: (String, String) -> Unit,
    onToggleExclusion: (ExclusionEntity) -> Unit,
    onDeleteExclusion: (ExclusionEntity) -> Unit,
    onBack: () -> Unit
) {
    var showAddExclusionDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Gestor de exclusiones", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "excl_add_btn") {
                Button(
                    onClick = { showAddExclusionDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("add_exclusion_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Proteger ruta o archivo")
                }
            }
            items(exclusions, key = { "excl_${it.id}" }) { entry ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Shield,
                            contentDescription = null,
                            tint = if (entry.isEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(entry.pattern, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Switch(checked = entry.isEnabled, onCheckedChange = { onToggleExclusion(entry) })
                        IconButton(onClick = { onDeleteExclusion(entry) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddExclusionDialog) {
        var pattern by remember { mutableStateOf("") }
        var label by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddExclusionDialog = false },
            icon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Nueva exclusión") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Las rutas que contengan este texto nunca serán modificadas.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Nombre (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = pattern,
                        onValueChange = { pattern = it },
                        label = { Text("Ruta, palabra clave o regex:…") },
                        supportingText = { Text("Ej: DCIM/Camera o regex:\\.tmp$") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("exclusion_pattern_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pattern.isNotBlank()) {
                            onAddExclusion(pattern, label)
                            showAddExclusionDialog = false
                        }
                    },
                    enabled = pattern.isNotBlank(),
                    modifier = Modifier.testTag("confirm_add_exclusion_button")
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddExclusionDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun HistorySubScreen(
    history: List<CleanHistoryEntity>,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.forLanguageTag("es")) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Historial", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (history.isNotEmpty()) {
                item(key = "hist_clear") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onClearHistory) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Vaciar historial")
                        }
                    }
                }
            }
            if (history.isEmpty()) {
                item(key = "hist_empty") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Aquí verás cada limpieza completada y el espacio recuperado.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(history, key = { "hist_${it.id}" }) { h ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(h.moduleSummary, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${dateFmt.format(Date(h.timestamp))} · ${h.itemsDeleted} elem.${if (h.isScheduled) " · Auto" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                Text(
                                    "+${ByteFormatter.format(h.bytesReclaimed)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchedulerSubScreen(
    isJobScheduled: Boolean,
    schedule: ScheduleConfigEntity?,
    onUpdateSchedule: (ScheduleConfigEntity) -> Unit,
    onBack: () -> Unit
) {
    val activeSchedule = schedule ?: ScheduleConfigEntity()

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Programador", onBack = onBack)
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Limpieza automática", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (isJobScheduled) "Activo cada ${activeSchedule.intervalHours} h" else "Pausado",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isJobScheduled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = activeSchedule.isEnabled,
                            onCheckedChange = { onUpdateSchedule(activeSchedule.copy(isEnabled = it)) },
                            modifier = Modifier.testTag("schedule_enable_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(12 to "12 h", 24 to "Diaria", 72 to "3 días", 168 to "Semanal").forEach { (hours, label) ->
                            FilterChip(
                                selected = activeSchedule.intervalHours == hours,
                                onClick = { onUpdateSchedule(activeSchedule.copy(intervalHours = hours)) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(6.dp))
                            Text("Solo mientras se carga", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = activeSchedule.requireCharging,
                            onCheckedChange = { onUpdateSchedule(activeSchedule.copy(requireCharging = it)) }
                        )
                    }
                }
            }
        }
    }
}
