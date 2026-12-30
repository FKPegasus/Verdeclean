package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.heightIn
import com.example.data.local.CleanHistoryEntity
import com.example.data.local.CleanerSettings
import com.example.data.model.AppTab
import com.example.data.model.CategoryTaskState
import com.example.data.model.CategoryTaskStatus
import com.example.data.model.ScanCategory
import com.example.engine.ByteFormatter
import com.example.ui.MainUiState
import com.example.ui.components.VerdeMascotBadge
import com.example.ui.theme.DeleteCrimson
import com.example.ui.theme.DeleteCrimsonOn
import com.example.ui.theme.GlowMint
import com.example.ui.theme.GlowMintDarkInk
import com.example.ui.theme.JetBrainsMono

@Composable
fun HomeScreen(
    uiState: MainUiState,
    cleanerSettings: CleanerSettings,
    history: List<CleanHistoryEntity>,
    totalReclaimedEver: Long,
    onContinueSetup: () -> Unit,
    onDismissSetupBanner: () -> Unit,
    onScanCategory: (ScanCategory) -> Unit,
    onCancelCategoryScan: (ScanCategory) -> Unit,
    onDismissCategoryResult: (ScanCategory) -> Unit,
    onDeleteCategory: (ScanCategory) -> Unit,
    onOpenCategory: (ScanCategory) -> Unit,
    onOpenControlSection: (Int) -> Unit,
    onConnectShizuku: () -> Unit,
    onOpenTab: (AppTab) -> Unit,
    onDismissCleanBanner: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_all_clean_1798615067468)
    } else null

    val caps = uiState.capabilities
    val showIncompleteBanner = !cleanerSettings.setupCompleted && !cleanerSettings.setupBannerDismissed
    val headerSubtitle = when {
        uiState.activeTasksCount > 0 -> "Analizando en segundo plano…"
        uiState.reclaimableBytes > 0L -> "${ByteFormatter.format(uiState.reclaimableBytes)} listos para revisar"
        uiState.candidates.isNotEmpty() -> "Elementos encontrados para revisar"
        history.isNotEmpty() -> "Limpio y ordenado · ${ByteFormatter.format(totalReclaimedEver)} liberados"
        else -> "Todo en orden."
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Centered mascot + brand title header
            item(key = "home_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VerdeMascotBadge(isScanning = uiState.activeTasksCount > 0, size = 76.dp) {
                        AsyncImage(
                            model = R.drawable.img_all_clean_1798615067468,
                            contentDescription = "Emblema VerdeClean",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "VerdeClean",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Setup incomplete mint banner (matching user reference)
            item(key = "home_setup_incomplete") {
                AnimatedVisibility(
                    visible = showIncompleteBanner,
                    enter = fadeIn() + slideInVertically { -it / 2 }
                ) {
                    val dark = isSystemInDarkTheme()
                    val bannerBg = if (dark) MaterialTheme.colorScheme.primaryContainer else GlowMint.copy(alpha = 0.78f)
                    val bannerInk = if (dark) MaterialTheme.colorScheme.onPrimaryContainer else GlowMintDarkInk
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = bannerBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_setup_incomplete_banner")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = R.drawable.img_all_clean_1798615067468,
                                    contentDescription = null,
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "La configuración está incompleta",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bannerInk
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Termina la configuración de VerdeClean para obtener los mejores resultados.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = bannerInk.copy(alpha = 0.9f)
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = onDismissSetupBanner,
                                    modifier = Modifier.testTag("home_setup_dismiss_button")
                                ) {
                                    Text(
                                        text = "Descartar",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = bannerInk
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = onContinueSetup,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("home_setup_continue_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SettingsSuggest,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Continuar configuración",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Post-clean celebratory pill banner
            item(key = "home_banner") {
                AnimatedVisibility(
                    visible = uiState.lastCleanBanner != null,
                    enter = fadeIn() + slideInVertically { -it / 2 }
                ) {
                    uiState.lastCleanBanner?.let { banner ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onDismissCleanBanner() }
                                .testTag("clean_success_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "${banner.itemsDeleted} eliminados · ${ByteFormatter.format(banner.bytesReclaimed)} liberados",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // 1. Buscador de cadáveres
            item(key = "home_cat_corpse") {
                StatefulScanCard(
                    icon = Icons.Outlined.FolderOff,
                    title = "Buscador de cadáveres",
                    description = "Datos pertenecientes a aplicaciones ya eliminadas.",
                    taskState = uiState.taskStateFor(ScanCategory.CORPSE),
                    isCleaning = uiState.isCleaning,
                    onScanClick = { onScanCategory(ScanCategory.CORPSE) },
                    onCancelClick = { onCancelCategoryScan(ScanCategory.CORPSE) },
                    onDismissResult = { onDismissCategoryResult(ScanCategory.CORPSE) },
                    onInspectClick = { onOpenCategory(ScanCategory.CORPSE) },
                    onDeleteClick = { onDeleteCategory(ScanCategory.CORPSE) },
                    tagPrefix = "home_card_corpse"
                )
            }

            // 2. Limpiador de Sistema
            item(key = "home_cat_system") {
                StatefulScanCard(
                    icon = Icons.Outlined.CleaningServices,
                    title = "Limpiador de Sistema",
                    description = "Temporales, caché, carpetas vacías, APKs y descargas.",
                    taskState = uiState.taskStateFor(ScanCategory.SYSTEM),
                    isCleaning = uiState.isCleaning,
                    onScanClick = { onScanCategory(ScanCategory.SYSTEM) },
                    onCancelClick = { onCancelCategoryScan(ScanCategory.SYSTEM) },
                    onDismissResult = { onDismissCategoryResult(ScanCategory.SYSTEM) },
                    onInspectClick = { onOpenCategory(ScanCategory.SYSTEM) },
                    onDeleteClick = { onDeleteCategory(ScanCategory.SYSTEM) },
                    tagPrefix = "home_card_system"
                )
            }

            // 3. Multimedia y Chats
            item(key = "home_cat_media") {
                StatefulScanCard(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = "Multimedia y Chats",
                    description = "Mensajería, capturas antiguas y fotos borrosas.",
                    taskState = uiState.taskStateFor(ScanCategory.MEDIA),
                    isCleaning = uiState.isCleaning,
                    onScanClick = { onScanCategory(ScanCategory.MEDIA) },
                    onCancelClick = { onCancelCategoryScan(ScanCategory.MEDIA) },
                    onDismissResult = { onDismissCategoryResult(ScanCategory.MEDIA) },
                    onInspectClick = { onOpenCategory(ScanCategory.MEDIA) },
                    onDeleteClick = { onDeleteCategory(ScanCategory.MEDIA) },
                    tagPrefix = "home_card_media"
                )
            }

            // 4. Deduplicador (solo título coincidente)
            item(key = "home_cat_duplicate") {
                StatefulScanCard(
                    icon = Icons.Outlined.ContentCopy,
                    title = "Deduplicador",
                    description = "Encuentra copias con el mismo título en tu dispositivo.",
                    taskState = uiState.taskStateFor(ScanCategory.DUPLICATE),
                    isCleaning = uiState.isCleaning,
                    onScanClick = { onScanCategory(ScanCategory.DUPLICATE) },
                    onCancelClick = { onCancelCategoryScan(ScanCategory.DUPLICATE) },
                    onDismissResult = { onDismissCategoryResult(ScanCategory.DUPLICATE) },
                    onInspectClick = { onOpenCategory(ScanCategory.DUPLICATE) },
                    onDeleteClick = { onDeleteCategory(ScanCategory.DUPLICATE) },
                    tagPrefix = "home_card_duplicate"
                )
            }

            // 5. Control de Aplicaciones y Espacio
            item(key = "home_apps") {
                StaticActionCard(
                    icon = Icons.Outlined.GridView,
                    title = "Control de Aplicaciones",
                    description = "Apps instaladas, espacio (${ByteFormatter.format(uiState.storage.availableBytes)} libres), RAM y alertas.",
                    statusText = if (uiState.installedApps.isNotEmpty()) "${uiState.installedApps.size} apps" else null,
                    isLoading = uiState.isLoadingApps,
                    loadingLabel = "Cargando aplicaciones instaladas…",
                    buttonLabel = "Abrir",
                    buttonIcon = Icons.Filled.Apps,
                    onCardClick = { onOpenControlSection(1) },
                    onButtonClick = { onOpenControlSection(1) },
                    modifier = Modifier.testTag("home_card_apps")
                )
            }

            // 6. Shizuku (conexión directa)
            item(key = "home_shizuku") {
                val statusLabel = when {
                    caps.shizukuPermissionGranted -> "Conectado"
                    caps.shizukuRunning -> "Listo para conectar"
                    caps.shizukuInstalled -> "Instalado · sin iniciar"
                    else -> "No instalado"
                }
                val actionLabel = when {
                    caps.shizukuPermissionGranted -> "Abrir"
                    caps.shizukuRunning -> "Conectar"
                    caps.shizukuInstalled -> "Iniciar"
                    else -> "Instalar"
                }
                StaticActionCard(
                    icon = Icons.Outlined.Terminal,
                    title = "Shizuku",
                    description = "Ejecución directa sin root para ART Dexopt, fstrim y WakeLocks.",
                    statusText = statusLabel,
                    isLoading = uiState.isRunningCommand,
                    loadingLabel = uiState.activeCommandTitle.ifBlank { "Ejecutando tarea en Shizuku…" },
                    buttonLabel = actionLabel,
                    buttonIcon = Icons.Filled.Terminal,
                    onCardClick = { onOpenControlSection(2) },
                    onButtonClick = {
                        if (caps.shizukuPermissionGranted) onOpenControlSection(2) else onConnectShizuku()
                    },
                    modifier = Modifier.testTag("home_card_shizuku")
                )
            }
        }
    }
}

@Composable
private fun StatefulScanCard(
    icon: ImageVector,
    title: String,
    description: String,
    taskState: CategoryTaskState,
    isCleaning: Boolean,
    onScanClick: () -> Unit,
    onCancelClick: () -> Unit,
    onDismissResult: () -> Unit,
    onInspectClick: () -> Unit,
    onDeleteClick: () -> Unit,
    tagPrefix: String
) {
    val isInteractiveIdle = taskState.status == CategoryTaskStatus.IDLE || taskState.status == CategoryTaskStatus.CLEAN
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && isInteractiveIdle) 0.985f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "card_scale"
    )

    val cardClickAction: () -> Unit = {
        when (taskState.status) {
            CategoryTaskStatus.HAS_RESULTS -> onInspectClick()
            CategoryTaskStatus.IDLE, CategoryTaskStatus.CLEAN -> onInspectClick()
            CategoryTaskStatus.SCANNING, CategoryTaskStatus.QUEUED -> Unit
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = cardClickAction
            )
            .testTag(tagPrefix)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

            AnimatedContent(
                targetState = taskState.status,
                transitionSpec = {
                    fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(160))
                },
                label = "card_state_transition"
            ) { status ->
                when (status) {
                    CategoryTaskStatus.SCANNING, CategoryTaskStatus.QUEUED -> {
                        InCardLoadingBody(
                            taskState = taskState,
                            isQueued = status == CategoryTaskStatus.QUEUED,
                            onCancelClick = onCancelClick,
                            tagPrefix = tagPrefix
                        )
                    }

                    CategoryTaskStatus.HAS_RESULTS -> {
                        InCardResultsBody(
                            count = taskState.itemCount,
                            bytes = taskState.totalBytes,
                            isCleaning = isCleaning,
                            onDismissResult = onDismissResult,
                            onInspectClick = onInspectClick,
                            onDeleteClick = onDeleteClick,
                            onRescanClick = onScanClick,
                            tagPrefix = tagPrefix
                        )
                    }

                    CategoryTaskStatus.IDLE, CategoryTaskStatus.CLEAN -> {
                        InCardIdleBody(
                            description = description,
                            isClean = status == CategoryTaskStatus.CLEAN,
                            enabled = !isCleaning,
                            onScanClick = onScanClick,
                            tagPrefix = tagPrefix
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InCardIdleBody(
    description: String,
    isClean: Boolean,
    enabled: Boolean,
    onScanClick: () -> Unit,
    tagPrefix: String
) {
    Column {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isClean) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Sin residuos",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Button(
                onClick = onScanClick,
                enabled = enabled,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier.testTag("${tagPrefix}_scan_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Escanear", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun InCardLoadingBody(
    taskState: CategoryTaskState,
    isQueued: Boolean,
    onCancelClick: () -> Unit,
    tagPrefix: String
) {
    val animatedProgress by animateFloatAsState(
        targetValue = taskState.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260),
        label = "card_progress_ring"
    )
    val percent = (animatedProgress * 100).toInt().coerceIn(0, 100)

    Column {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = taskState.stageTitle.ifBlank {
                            if (isQueued) "En cola" else "Generando rutas de búsqueda"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = taskState.detail.ifBlank {
                            if (isQueued) "Esperando turno…" else "Analizando archivos"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isQueued) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                        )
                    } else {
                        CircularProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.size(42.dp),
                            strokeWidth = 3.dp,
                            strokeCap = StrokeCap.Round,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                        )
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(
                onClick = onCancelClick,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier.testTag("${tagPrefix}_cancel_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Cancel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Cancelar",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun InCardResultsBody(
    count: Int,
    bytes: Long,
    isCleaning: Boolean,
    onDismissResult: () -> Unit,
    onInspectClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onRescanClick: () -> Unit,
    tagPrefix: String
) {
    val label = if (count == 1) "1 elemento encontrado" else "$count elementos encontrados"

    Column {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Se puede liberar ${ByteFormatter.format(bytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismissResult,
                    modifier = Modifier.testTag("${tagPrefix}_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Descartar resultados",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onInspectClick,
                modifier = Modifier.testTag("${tagPrefix}_inspect_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = "Ver detalles",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDeleteClick,
                    enabled = !isCleaning,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeleteCrimson,
                        contentColor = DeleteCrimsonOn
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("${tagPrefix}_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Borrar", style = MaterialTheme.typography.labelLarge)
                }

                FilledIconButton(
                    onClick = onRescanClick,
                    enabled = !isCleaning,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .size(width = 56.dp, height = 48.dp)
                        .testTag("${tagPrefix}_rescan_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Volver a escanear",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StaticActionCard(
    icon: ImageVector,
    title: String,
    description: String,
    statusText: String?,
    isLoading: Boolean = false,
    loadingLabel: String = "",
    buttonLabel: String,
    buttonIcon: ImageVector,
    onCardClick: () -> Unit,
    onButtonClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "static_card_press"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onCardClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            if (isLoading) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = loadingLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        )
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (statusText != null) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Button(
                    onClick = onButtonClick,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = buttonIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
