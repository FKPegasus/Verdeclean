package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AdUnits
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CleanerSettings
import com.example.engine.ByteFormatter

@Composable
internal fun SettingsSubTopBar(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("settings_sub_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver a Ajustes",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
    )
}

@Composable
internal fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    requiresRootNote: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    val contentAlpha = if (enabled) 1f else 0.48f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(contentAlpha),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (requiresRootNote && !enabled) "$subtitle (requiere Root)" else subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled,
            thumbContent = if (!enabled && requiresRootNote) {
                {
                    Icon(
                        imageVector = Icons.Outlined.Block,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            } else null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
internal fun SettingsValueRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun CorpseSettingsSubScreen(
    settings: CleanerSettings,
    hasRoot: Boolean,
    onUpdate: ((CleanerSettings) -> CleanerSettings) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Buscador de cadáveres", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 112.dp)) {
            item(key = "corpse_h_monitor") { SettingsSectionHeader("Monitor de desinstalación") }
            item(key = "corpse_monitor") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.FilterAlt,
                    title = "Monitor de desinstalación",
                    subtitle = "Escanear automáticamente remanentes cuando una aplicación es removida.",
                    checked = settings.corpseUninstallMonitor,
                    onCheckedChange = { enabled ->
                        onUpdate {
                            it.copy(
                                corpseUninstallMonitor = enabled,
                                corpseAutoDelete = if (!enabled) false else it.corpseAutoDelete
                            )
                        }
                    }
                )
            }
            item(key = "corpse_autodel") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.AutoDelete,
                    title = "Eliminación automática",
                    subtitle = "Eliminar automáticamente cualquier remanente relacionado con la aplicación desinstalada.",
                    checked = settings.corpseAutoDelete,
                    enabled = settings.corpseUninstallMonitor,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseAutoDelete = v) } }
                )
            }

            item(key = "corpse_h_risk") { SettingsSectionHeader("Nivel de riesgo") }
            item(key = "corpse_desirable") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Image,
                    title = "Incluir remanentes deseables",
                    subtitle = "Archivos que podrías querer conservar incluso si la app fue desinstalada, como fotos o respaldos.",
                    checked = settings.corpseIncludeDesirableRemnants,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseIncludeDesirableRemnants = v) } }
                )
            }
            item(key = "corpse_common") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.WarningAmber,
                    title = "Incluir nombres comunes",
                    subtitle = "Carpetas con nombres genéricos como \"Notas\" o \"Fotos\" que podrían pertenecer a varias apps.",
                    checked = settings.corpseIncludeCommonNames,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseIncludeCommonNames = v) } }
                )
            }

            item(key = "corpse_h_filter") { SettingsSectionHeader("Filtro") }
            item(key = "corpse_sd") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.SdStorage,
                    title = "Tarjeta SD",
                    subtitle = "Almacenamiento público general, interno y externo.",
                    checked = settings.corpseFilterSdCard,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterSdCard = v) } }
                )
            }
            item(key = "corpse_media") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.PermMedia,
                    title = "Medios públicos",
                    subtitle = "Archivos multimedia públicos recibidos a través de aplicaciones.",
                    checked = settings.corpseFilterPublicMedia,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterPublicMedia = v) } }
                )
            }
            item(key = "corpse_pubdata") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.FolderOpen,
                    title = "Datos públicos de la aplicación",
                    subtitle = "Datos no sensibles como cachés de mapas y archivos temporales.",
                    checked = settings.corpseFilterPublicAppData,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterPublicAppData = v) } }
                )
            }
            item(key = "corpse_obb") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.SportsEsports,
                    title = "Recursos OBB",
                    subtitle = "Recursos adicionales de la aplicación, por ejemplo activos de juegos.",
                    checked = settings.corpseFilterObbResources,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterObbResources = v) } }
                )
            }
            item(key = "corpse_privdata") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = "Datos privados de la aplicación",
                    subtitle = "Credenciales, ajustes internos y cachés del navegador.",
                    checked = settings.corpseFilterPrivateAppData,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterPrivateAppData = v) } }
                )
            }
            item(key = "corpse_dalvik") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Memory,
                    title = "Caché Dalvik",
                    subtitle = "Datos de ejecución de aplicaciones en caché.",
                    checked = settings.corpseFilterDalvikCache,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterDalvikCache = v) } }
                )
            }
            item(key = "corpse_art") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Code,
                    title = "Perfiles ART",
                    subtitle = "Perfiles usados por Android para optimizar el rendimiento.",
                    checked = settings.corpseFilterArtProfiles,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterArtProfiles = v) } }
                )
            }
            item(key = "corpse_libs") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Extension,
                    title = "Bibliotecas de aplicaciones",
                    subtitle = "Datos de bibliotecas relacionados con aplicaciones.",
                    checked = settings.corpseFilterAppLibraries,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterAppLibraries = v) } }
                )
            }
            item(key = "corpse_sources") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Inventory2,
                    title = "Fuentes de aplicaciones",
                    subtitle = "Ubicaciones de instalación donde residen los APKs.",
                    checked = settings.corpseFilterAppSources,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterAppSources = v) } }
                )
            }
            item(key = "corpse_privsources") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Lock,
                    title = "Fuentes de aplicaciones privadas",
                    subtitle = "Datos de instalación restringidos de aplicaciones protegidas.",
                    checked = settings.corpseFilterPrivateAppSources,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterPrivateAppSources = v) } }
                )
            }
            item(key = "corpse_enc") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Security,
                    title = "Recursos cifrados de aplicaciones",
                    subtitle = "Activos protegidos adicionales de apps o juegos.",
                    checked = settings.corpseFilterEncryptedAppResources,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(corpseFilterEncryptedAppResources = v) } }
                )
            }
        }
    }
}

@Composable
internal fun SystemCleanerSettingsSubScreen(
    settings: CleanerSettings,
    hasRoot: Boolean,
    onUpdate: ((CleanerSettings) -> CleanerSettings) -> Unit,
    onBack: () -> Unit
) {
    var showAgeDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Limpiador de Sistema", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 112.dp)) {
            item(key = "sys_h_generic") { SettingsSectionHeader("Filtro genérico") }
            item(key = "sys_logs") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.BugReport,
                    title = "Archivos de registro del sistema",
                    subtitle = "Archivos de registro (p. ej. *.log) en varias ubicaciones.",
                    checked = settings.sysLogFiles,
                    onCheckedChange = { v -> onUpdate { it.copy(sysLogFiles = v) } }
                )
            }
            item(key = "sys_ads") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.AdUnits,
                    title = "Archivos de anuncios",
                    subtitle = "Archivos creados por o para publicidad.",
                    checked = settings.sysAdFiles,
                    onCheckedChange = { v -> onUpdate { it.copy(sysAdFiles = v) } }
                )
            }
            item(key = "sys_empty") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Folder,
                    title = "Carpetas vacías",
                    subtitle = "Carpetas sin contenido en el dispositivo.",
                    checked = settings.sysEmptyFolders,
                    onCheckedChange = { v -> onUpdate { it.copy(sysEmptyFolders = v) } }
                )
            }
            item(key = "sys_apks") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Inventory2,
                    title = "APKs inútiles",
                    subtitle = "Instaladores que ya no se necesitan según las apps instaladas.",
                    checked = settings.sysObsoleteApks,
                    onCheckedChange = { v -> onUpdate { it.copy(sysObsoleteApks = v) } }
                )
            }
            item(key = "sys_apk_same") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Sync,
                    title = "Incluir la misma versión",
                    subtitle = "Incluye APKs iguales a la versión instalada. Desactiva para detectar solo versiones anteriores.",
                    checked = settings.sysIncludeSameApkVersion,
                    enabled = settings.sysObsoleteApks,
                    onCheckedChange = { v -> onUpdate { it.copy(sysIncludeSameApkVersion = v) } }
                )
            }
            item(key = "sys_trash") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.DeleteOutline,
                    title = "Archivos en papelera",
                    subtitle = "Archivos marcados para eliminación en papeleras locales.",
                    checked = settings.sysTrashFiles,
                    onCheckedChange = { v -> onUpdate { it.copy(sysTrashFiles = v) } }
                )
            }
            item(key = "sys_shots") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Screenshot,
                    title = "Capturas de pantalla",
                    subtitle = "Capturas más antiguas que ${settings.sysScreenshotMaxAgeDays} días.",
                    checked = settings.sysScreenshots,
                    onCheckedChange = { v -> onUpdate { it.copy(sysScreenshots = v) } }
                )
            }
            item(key = "sys_shot_age") {
                SettingsValueRow(
                    icon = Icons.Outlined.History,
                    title = "Antigüedad de la captura de pantalla",
                    valueText = "${settings.sysScreenshotMaxAgeDays} días",
                    subtitle = "Antigüedad mínima para considerar su eliminación.",
                    onClick = { showAgeDialog = true }
                )
            }
            item(key = "sys_lost") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Usb,
                    title = "Carpetas LOST.DIR",
                    subtitle = "Archivos temporales creados al transferir datos entre dispositivos.",
                    checked = settings.sysLostDir,
                    onCheckedChange = { v -> onUpdate { it.copy(sysLostDir = v) } }
                )
            }
            item(key = "sys_linux") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Computer,
                    title = "Archivos Linux",
                    subtitle = "Archivos y carpetas creados al conectar el teléfono a Linux.",
                    checked = settings.sysLinuxFiles,
                    onCheckedChange = { v -> onUpdate { it.copy(sysLinuxFiles = v) } }
                )
            }
            item(key = "sys_mac") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Computer,
                    title = "Archivos Mac",
                    subtitle = "Archivos .DS_Store y metadatos creados desde macOS.",
                    checked = settings.sysMacFiles,
                    onCheckedChange = { v -> onUpdate { it.copy(sysMacFiles = v) } }
                )
            }
            item(key = "sys_win") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Computer,
                    title = "Archivos de Windows",
                    subtitle = "Archivos Thumbs.db y desktop.ini creados desde Windows.",
                    checked = settings.sysWindowsFiles,
                    onCheckedChange = { v -> onUpdate { it.copy(sysWindowsFiles = v) } }
                )
            }
            item(key = "sys_temp") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Schedule,
                    title = "Archivos temporales del sistema",
                    subtitle = "Temporales y respaldos de corta duración (.tmp, .bak, .chk).",
                    checked = settings.sysTempFiles,
                    onCheckedChange = { v -> onUpdate { it.copy(sysTempFiles = v) } }
                )
            }
            item(key = "sys_thumbs") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.ThumbUp,
                    title = "Imágenes de miniatura",
                    subtitle = "Vistas previas en caché para imágenes y videos.",
                    checked = settings.sysThumbnails,
                    onCheckedChange = { v -> onUpdate { it.copy(sysThumbnails = v) } }
                )
            }
            item(key = "sys_analytics") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Analytics,
                    title = "Archivos de análisis",
                    subtitle = "Datos relacionados con analíticas y seguimiento de errores.",
                    checked = settings.sysAnalyticsFiles,
                    onCheckedChange = { v -> onUpdate { it.copy(sysAnalyticsFiles = v) } }
                )
            }

            item(key = "sys_h_spec") { SettingsSectionHeader("Filtro específico") }
            item(key = "sys_anr") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.WarningAmber,
                    title = "Errores ANR",
                    subtitle = "Trazas de eventos de «aplicación no responde».",
                    checked = settings.sysAnrErrors,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(sysAnrErrors = v) } }
                )
            }
            item(key = "sys_local_tmp") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Smartphone,
                    title = "Archivos temporales locales",
                    subtitle = "Temporales del sistema y depuración.",
                    checked = settings.sysLocalTemp,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(sysLocalTemp = v) } }
                )
            }
            item(key = "sys_dl_cache") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Download,
                    title = "Caché de descarga",
                    subtitle = "Carpeta del sistema usada para descargas OTA.",
                    checked = settings.sysDownloadCache,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(sysDownloadCache = v) } }
                )
            }
            item(key = "sys_dropbox") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.BugReport,
                    title = "Buzón de registro",
                    subtitle = "Depósito interno donde el sistema almacena registros.",
                    checked = settings.sysDropboxLogs,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(sysDropboxLogs = v) } }
                )
            }
            item(key = "sys_recent") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.History,
                    title = "Tareas recientes",
                    subtitle = "Historial del selector de aplicaciones recientes.",
                    checked = settings.sysRecentTasks,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(sysRecentTasks = v) } }
                )
            }
            item(key = "sys_tomb") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.FolderOff,
                    title = "Residuos de fallos del sistema",
                    subtitle = "Volcados generados cuando fallan procesos nativos.",
                    checked = settings.sysCrashTombstones,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(sysCrashTombstones = v) } }
                )
            }
            item(key = "sys_usage") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.DataUsage,
                    title = "Estadísticas de uso",
                    subtitle = "Archivos de métricas internas de uso de apps.",
                    checked = settings.sysUsageStats,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(sysUsageStats = v) } }
                )
            }
            item(key = "sys_inst_cache") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Apps,
                    title = "Caché del instalador",
                    subtitle = "Datos en caché del gestor de paquetes.",
                    checked = settings.sysInstallerCache,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(sysInstallerCache = v) } }
                )
            }
        }
    }

    if (showAgeDialog) {
        OptionPickerDialog(
            title = "Antigüedad de capturas",
            options = listOf(7, 14, 30, 60, 90),
            selected = settings.sysScreenshotMaxAgeDays,
            labelFor = { "$it días" },
            onSelect = { days ->
                onUpdate { it.copy(sysScreenshotMaxAgeDays = days) }
                showAgeDialog = false
            },
            onDismiss = { showAgeDialog = false }
        )
    }
}

@Composable
internal fun AppCleanerSettingsSubScreen(
    settings: CleanerSettings,
    hasRoot: Boolean,
    hasShizuku: Boolean,
    onUpdate: ((CleanerSettings) -> CleanerSettings) -> Unit,
    onBack: () -> Unit
) {
    var showMinSizeDialog by remember { mutableStateOf(false) }
    var showMinAgeDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Multimedia y Apps", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 112.dp)) {
            item(key = "app_h_gen") { SettingsSectionHeader("General") }
            item(key = "app_sys") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Apps,
                    title = "Incluir aplicaciones del sistema",
                    subtitle = "Considera también los paquetes preinstalados.",
                    checked = settings.appIncludeSystemApps,
                    onCheckedChange = { v -> onUpdate { it.copy(appIncludeSystemApps = v) } }
                )
            }
            item(key = "app_users") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Group,
                    title = "Incluir a otros usuarios",
                    subtitle = "Aplicaciones de otros perfiles de usuario en el dispositivo.",
                    checked = settings.appIncludeOtherUsers,
                    enabled = hasRoot,
                    requiresRootNote = true,
                    onCheckedChange = { v -> onUpdate { it.copy(appIncludeOtherUsers = v) } }
                )
            }
            item(key = "app_running") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Sync,
                    title = "Incluir aplicaciones en ejecución",
                    subtitle = "Incluye apps activas actualmente.",
                    checked = settings.appIncludeRunningApps,
                    onCheckedChange = { v -> onUpdate { it.copy(appIncludeRunningApps = v) } }
                )
            }
            item(key = "app_min_size") {
                SettingsValueRow(
                    icon = Icons.Outlined.Storage,
                    title = "Tamaño mínimo",
                    valueText = if (settings.appMinSizeBytes == 0L) "0 kB" else ByteFormatter.format(settings.appMinSizeBytes),
                    subtitle = "Omitir archivos por debajo de este tamaño.",
                    onClick = { showMinSizeDialog = true }
                )
            }
            item(key = "app_min_age") {
                SettingsValueRow(
                    icon = Icons.Outlined.History,
                    title = "Antigüedad mínima",
                    valueText = if (settings.appMinAgeHours >= 24) "${settings.appMinAgeHours / 24} días" else "${settings.appMinAgeHours} horas",
                    subtitle = "Omitir archivos más recientes que esta antigüedad.",
                    onClick = { showMinAgeDialog = true }
                )
            }
            item(key = "app_inacc") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = "Incluir cachés inaccesibles",
                    subtitle = "Automatizar borrado en ajustes del sistema mediante accesibilidad.",
                    checked = settings.appIncludeInaccessibleCaches,
                    onCheckedChange = { v -> onUpdate { it.copy(appIncludeInaccessibleCaches = v) } }
                )
            }
            item(key = "app_force_stop") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Block,
                    title = "Forzar detención antes de limpiar",
                    subtitle = "Detiene la app vía Shizuku o Root antes de limpiar su caché.",
                    checked = settings.appForceStopBeforeClean,
                    enabled = hasRoot || hasShizuku,
                    onCheckedChange = { v -> onUpdate { it.copy(appForceStopBeforeClean = v) } }
                )
            }

            item(key = "app_h_generic") { SettingsSectionHeader("Filtro genérico") }
            item(key = "app_pub_cache") {
                SettingsSwitchRow(Icons.Outlined.Cached, "Cachés públicos predeterminados", "Cachés accesibles bajo Android/data.", settings.appPublicCaches) { v -> onUpdate { it.copy(appPublicCaches = v) } }
            }
            item(key = "app_priv_cache") {
                SettingsSwitchRow(Icons.Outlined.Cached, "Cachés privados predeterminados", "Cachés privados de las aplicaciones.", settings.appPrivateCaches) { v -> onUpdate { it.copy(appPrivateCaches = v) } }
            }
            item(key = "app_hid_cache") {
                SettingsSwitchRow(Icons.Outlined.VisibilityOff, "Cachés ocultos", "Cachés de propósito general en rutas ocultas.", settings.appHiddenCaches) { v -> onUpdate { it.copy(appHiddenCaches = v) } }
            }
            item(key = "app_media_thumb") {
                SettingsSwitchRow(Icons.Outlined.PhotoLibrary, "Miniaturas de medios", "Vistas previas de imagen, video y audio.", settings.appMediaThumbnails) { v -> onUpdate { it.copy(appMediaThumbnails = v) } }
            }
            item(key = "app_code_cache") {
                SettingsSwitchRow(Icons.Outlined.Code, "Caché de código", "Bloques de código compilados en caché.", settings.appCodeCache) { v -> onUpdate { it.copy(appCodeCache = v) } }
            }
            item(key = "app_ads") {
                SettingsSwitchRow(Icons.Outlined.AdUnits, "Datos de publicidad", "Medios y cachés relacionados con anuncios.", settings.appAdData) { v -> onUpdate { it.copy(appAdData = v) } }
            }
            item(key = "app_err") {
                SettingsSwitchRow(Icons.Outlined.BugReport, "Reporte de errores", "Registros de errores o volcados de fallos.", settings.appErrorReports) { v -> onUpdate { it.copy(appErrorReports = v) } }
            }
            item(key = "app_analytics") {
                SettingsSwitchRow(Icons.Outlined.Analytics, "Analíticas", "Estadísticas en caché de uso interno.", settings.appAnalytics) { v -> onUpdate { it.copy(appAnalytics = v) } }
            }
            item(key = "app_games") {
                SettingsSwitchRow(Icons.Outlined.SportsEsports, "Archivos de juegos", "Recursos temporales que se vuelven a descargar.", settings.appGameFiles) { v -> onUpdate { it.copy(appGameFiles = v) } }
            }
            item(key = "app_offline") {
                SettingsSwitchRow(Icons.Outlined.WifiOff, "Caché sin conexión", "Datos guardados para uso sin red (p. ej. mapas).", settings.appOfflineCache) { v -> onUpdate { it.copy(appOfflineCache = v) } }
            }
            item(key = "app_trash") {
                SettingsSwitchRow(Icons.Outlined.DeleteOutline, "Papeleras de reciclaje", "Archivos eliminados que permanecen en carpetas de papelera.", settings.appRecycleBins) { v -> onUpdate { it.copy(appRecycleBins = v) } }
            }
            item(key = "app_webview") {
                SettingsSwitchRow(Icons.Outlined.Language, "Archivos de vista web", "Caché de WebView usada dentro de apps.", settings.appWebViewFiles) { v -> onUpdate { it.copy(appWebViewFiles = v) } }
            }
            item(key = "app_shortcuts") {
                SettingsSwitchRow(Icons.Outlined.Image, "Íconos de acceso a las aplicaciones", "Íconos en caché para accesos directos y compartir.", settings.appShortcutIcons) { v -> onUpdate { it.copy(appShortcutIcons = v) } }
            }

            item(key = "app_h_spec") { SettingsSectionHeader("Filtro específico") }
            item(key = "msg_wa_bak") {
                SettingsSwitchRow(Icons.Outlined.Backup, "Respaldos de WhatsApp", "Eliminar copias adicionales y conservar solo la más reciente.", settings.appWhatsAppBackups) { v -> onUpdate { it.copy(appWhatsAppBackups = v) } }
            }
            item(key = "msg_wa_rec") {
                SettingsSwitchRow(Icons.Outlined.Chat, "Archivos recibidos de WhatsApp", "Multimedia y notas recibidas en chats.", settings.appWhatsAppReceived) { v -> onUpdate { it.copy(appWhatsAppReceived = v) } }
            }
            item(key = "msg_wa_sent") {
                SettingsSwitchRow(Icons.Outlined.Send, "Archivos enviados de WhatsApp", "Archivos enviados desde WhatsApp a otros.", settings.appWhatsAppSent) { v -> onUpdate { it.copy(appWhatsAppSent = v) } }
            }
            item(key = "msg_tg") {
                SettingsSwitchRow(Icons.Outlined.Forum, "Archivos multimedia de Telegram", "Caché recibida o enviada a través de Telegram.", settings.appTelegramMedia) { v -> onUpdate { it.copy(appTelegramMedia = v) } }
            }
            item(key = "msg_discord") {
                SettingsSwitchRow(Icons.Outlined.Forum, "Archivos de Discord", "GIFs y cachés multimedia de Discord.", settings.appDiscordMedia) { v -> onUpdate { it.copy(appDiscordMedia = v) } }
            }
            item(key = "msg_threema") {
                SettingsSwitchRow(Icons.Outlined.Chat, "Threema", "Archivos recibidos a través de Threema.", settings.appThreemaMedia) { v -> onUpdate { it.copy(appThreemaMedia = v) } }
            }
            item(key = "msg_wechat") {
                SettingsSwitchRow(Icons.Outlined.Chat, "WeChat", "Archivos de conversaciones y momentos de WeChat.", settings.appWeChatMedia) { v -> onUpdate { it.copy(appWeChatMedia = v) } }
            }
            item(key = "msg_viber") {
                SettingsSwitchRow(Icons.Outlined.Chat, "Viber", "Archivos en caché que se vuelven a descargar al ver el chat.", settings.appViberMedia) { v -> onUpdate { it.copy(appViberMedia = v) } }
            }
            item(key = "msg_qq") {
                SettingsSwitchRow(Icons.Outlined.Chat, "Chat QQ", "Archivos enviados o recibidos en QQ.", settings.appQqMedia) { v -> onUpdate { it.copy(appQqMedia = v) } }
            }
        }
    }

    if (showMinSizeDialog) {
        OptionPickerDialog(
            title = "Tamaño mínimo",
            options = listOf(0L, 49L * 1024L, 256L * 1024L, 1024L * 1024L, 5L * 1024L * 1024L, 10L * 1024L * 1024L),
            selected = settings.appMinSizeBytes,
            labelFor = { if (it == 0L) "Sin mínimo (0 kB)" else ByteFormatter.format(it) },
            onSelect = { bytes ->
                onUpdate { it.copy(appMinSizeBytes = bytes) }
                showMinSizeDialog = false
            },
            onDismiss = { showMinSizeDialog = false }
        )
    }

    if (showMinAgeDialog) {
        OptionPickerDialog(
            title = "Antigüedad mínima",
            options = listOf(0, 6, 24, 72, 168, 720),
            selected = settings.appMinAgeHours,
            labelFor = { h ->
                when {
                    h == 0 -> "0 horas (todos)"
                    h < 24 -> "$h horas"
                    else -> "${h / 24} días"
                }
            },
            onSelect = { hours ->
                onUpdate { it.copy(appMinAgeHours = hours) }
                showMinAgeDialog = false
            },
            onDismiss = { showMinAgeDialog = false }
        )
    }
}

@Composable
internal fun DeduplicatorSettingsSubScreen(
    settings: CleanerSettings,
    onUpdate: ((CleanerSettings) -> CleanerSettings) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Deduplicador", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 112.dp)) {
            item(key = "dup_h") { SettingsSectionHeader("Criterios de coincidencia") }
            item(key = "dup_title") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.ContentCopy,
                    title = "Solo si coincide el título",
                    subtitle = "Agrupa archivos únicamente cuando su nombre base coincide (p. ej. foto.jpg y foto (1).jpg).",
                    checked = settings.dupRequireMatchingTitle,
                    onCheckedChange = { v -> onUpdate { it.copy(dupRequireMatchingTitle = v) } }
                )
            }
            item(key = "dup_hash") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Security,
                    title = "Verificación estricta SHA-256",
                    subtitle = "Compara el contenido byte por byte para evitar falsos positivos.",
                    checked = settings.dupVerifySha256,
                    onCheckedChange = { v -> onUpdate { it.copy(dupVerifySha256 = v) } }
                )
            }
            item(key = "dup_keep") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.History,
                    title = "Conservar la copia más reciente",
                    subtitle = "Si se desactiva, se conservará la copia más antigua de cada grupo.",
                    checked = settings.dupKeepNewest,
                    onCheckedChange = { v -> onUpdate { it.copy(dupKeepNewest = v) } }
                )
            }
        }
    }
}

@Composable
internal fun GeneralSettingsSubScreen(
    settings: CleanerSettings,
    onUpdate: ((CleanerSettings) -> CleanerSettings) -> Unit,
    onResetAll: () -> Unit,
    onBack: () -> Unit
) {
    var showRetentionDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "General", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 112.dp)) {
            item(key = "gen_h") { SettingsSectionHeader("Seguridad") }
            item(key = "gen_confirm") {
                SettingsSwitchRow(
                    icon = Icons.Outlined.WarningAmber,
                    title = "Confirmar antes de borrar",
                    subtitle = "Muestra un aviso de confirmación antes de eliminar archivos permanentemente.",
                    checked = settings.confirmBeforeDelete,
                    onCheckedChange = { v -> onUpdate { it.copy(confirmBeforeDelete = v) } }
                )
            }
            item(key = "gen_retention") {
                SettingsValueRow(
                    icon = Icons.Outlined.History,
                    title = "Retención del historial",
                    valueText = "${settings.historyRetentionDays} días",
                    subtitle = "Período sugerido para conservar registros de limpieza locales.",
                    onClick = { showRetentionDialog = true }
                )
            }
            item(key = "gen_reset") {
                SettingsNavRow(
                    icon = Icons.Outlined.RestartAlt,
                    title = "Restablecer filtros",
                    subtitle = "Vuelve todos los filtros y preferencias a sus valores recomendados.",
                    onClick = onResetAll
                )
            }
        }
    }

    if (showRetentionDialog) {
        OptionPickerDialog(
            title = "Retención del historial",
            options = listOf(30, 90, 180, 365),
            selected = settings.historyRetentionDays,
            labelFor = { "$it días" },
            onSelect = { days ->
                onUpdate { it.copy(historyRetentionDays = days) }
                showRetentionDialog = false
            },
            onDismiss = { showRetentionDialog = false }
        )
    }
}

@Composable
internal fun BackupRestoreSubScreen(
    exclusionsCount: Int,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Copia de seguridad y restauración", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Respaldo local cifrado por Android", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Guarda todos tus filtros, umbrales y tus $exclusionsCount reglas de exclusión en un archivo JSON local para restaurarlos cuando quieras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = onExportBackup,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_export_button")
            ) {
                Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Exportar copia de seguridad")
            }
            OutlinedButton(
                onClick = onImportBackup,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_import_button")
            ) {
                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Restaurar desde archivo")
            }
        }
    }
}

@Composable
internal fun AboutSettingsSubScreen(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(title = "Acerca de VerdeClean", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("VerdeClean", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Versión 1.0 · Limpieza real y mantenimiento transparente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "100% local, sin publicidad y sin trucos falsos de memoria RAM. Respeta siempre tus exclusiones y los permisos del sistema Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> OptionPickerDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = option == selected,
                            onClick = { onSelect(option) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(labelFor(option), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}
