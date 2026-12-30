package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CleanCandidate
import com.example.data.model.ScanCategory
import com.example.engine.BlurDetector
import com.example.engine.ByteFormatter
import com.example.ui.MainUiState
import com.example.ui.components.GuidedTourCard
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SparkLime
import java.io.File

@Composable
fun CleanerScreen(
    uiState: MainUiState,
    onSelectFilter: (ScanCategory?) -> Unit,
    onToggleCandidate: (String) -> Unit,
    onSetAllVisible: (Boolean) -> Unit,
    onSmartDuplicateKeep: (Boolean) -> Unit,
    onProtectCandidate: (CleanCandidate) -> Unit,
    onRequestDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onRescan: () -> Unit,
    showGuidedTours: Boolean = false,
    onDismissTour: (String) -> Unit = {}
) {
    val visibleItems = remember(uiState.candidates, uiState.selectedCleanerFilter) {
        if (uiState.selectedCleanerFilter == null) uiState.candidates
        else uiState.candidates.filter { it.category == uiState.selectedCleanerFilter }
    }
    val hasDuplicates = remember(uiState.candidates) {
        uiState.candidates.any { it.category == ScanCategory.DUPLICATE }
    }
    val selectedVisibleCount = visibleItems.count { it.isSelected }
    var previewItem by remember { mutableStateOf<CleanCandidate?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Limpieza profunda",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Vista previa segura antes de eliminar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRescan,
                    enabled = !uiState.isScanning && !uiState.isCleaning,
                    modifier = Modifier.testTag("cleaner_rescan_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Radar,
                        contentDescription = "Reescanear",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (uiState.isScanning || uiState.isCleaning) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }

            // Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.selectedCleanerFilter == null,
                    onClick = { onSelectFilter(null) },
                    label = { Text("Todo (${uiState.candidates.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("filter_chip_all")
                )
                ScanCategory.entries.forEach { cat ->
                    val count = uiState.countForCategory(cat)
                    FilterChip(
                        selected = uiState.selectedCleanerFilter == cat,
                        onClick = { onSelectFilter(cat) },
                        label = { Text("${cat.label} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("filter_chip_${cat.name.lowercase()}")
                    )
                }
            }

            if (showGuidedTours && "cleaner" !in uiState.dismissedTours) {
                GuidedTourCard(
                    title = "Revisa antes de borrar",
                    body = "Toca una miniatura para previsualizar fotos o usa el escudo para añadir rutas a tus exclusiones (soporta regex:).",
                    onDismiss = { onDismissTour("cleaner") },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Selection & Smart Duplicate Controls
            if (visibleItems.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val deletableVisibleCount = visibleItems.count { !it.isOriginalInGroup }
                    if (deletableVisibleCount > 0) {
                        TextButton(
                            onClick = { onSetAllVisible(selectedVisibleCount < deletableVisibleCount) },
                            modifier = Modifier.testTag("toggle_select_all_button")
                        ) {
                            Text(
                                if (selectedVisibleCount < deletableVisibleCount) "Marcar todo"
                                else "Desmarcar"
                            )
                        }
                    }
                    if (hasDuplicates && (uiState.selectedCleanerFilter == null || uiState.selectedCleanerFilter == ScanCategory.DUPLICATE)) {
                        TextButton(
                            onClick = { onSmartDuplicateKeep(false) },
                            modifier = Modifier.testTag("dup_keep_oldest_button")
                        ) {
                            Text("Conservar más antiguo")
                        }
                        TextButton(
                            onClick = { onSmartDuplicateKeep(true) },
                            modifier = Modifier.testTag("dup_keep_newest_button")
                        ) {
                            Text("Conservar más nuevo")
                        }
                    }
                }
            }

            // Main list or cheerful spotless empty state
            if (visibleItems.isEmpty() && !uiState.isScanning) {
                SpotlessEmptyState(
                    filter = uiState.selectedCleanerFilter,
                    onRescan = onRescan,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleItems, key = { it.id }) { item ->
                        CandidatePreviewCard(
                            item = item,
                            onToggle = { onToggleCandidate(item.id) },
                            onProtect = { onProtectCandidate(item) },
                            onPreview = { previewItem = item }
                        )
                    }
                }
            }

            // Sticky Bottom Action Bar (Mandatory Preview Confirmation)
            AnimatedVisibility(
                visible = uiState.candidates.isNotEmpty(),
                enter = fadeIn() + slideInVertically { it }
            ) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ByteFormatter.format(uiState.selectedBytes),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMono,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${uiState.selectedCandidates.size} de ${uiState.candidates.size} seleccionados",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Button(
                            onClick = onRequestDelete,
                            enabled = uiState.selectedCandidates.isNotEmpty() && !uiState.isCleaning,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier.testTag("cleaner_confirm_bar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Limpiar ahora", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    if (uiState.showConfirmDeleteDialog) {
        AlertDialog(
            onDismissRequest = onDismissDeleteDialog,
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = null,
                    tint = CoralAlert
                )
            },
            title = {
                Text("Confirmar limpieza real")
            },
            text = {
                Text(
                    "Se eliminarán permanentemente ${uiState.selectedCandidates.size} elemento(s) y se liberarán aproximadamente ${ByteFormatter.format(uiState.selectedBytes)}. Las rutas en tu lista de exclusión no se tocarán."
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("confirm_delete_dialog_ok")
                ) {
                    Text("Eliminar ahora")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissDeleteDialog,
                    modifier = Modifier.testTag("confirm_delete_dialog_cancel")
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
    previewItem?.let { item ->
        val model: Any? = item.filePath?.let { File(it) } ?: item.uriString
        AlertDialog(
            onDismissRequest = { previewItem = null },
            title = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (BlurDetector.isImageFile(item.name) && model != null) {
                        AsyncImage(
                            model = model,
                            contentDescription = item.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                    }
                    Text(item.displayPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${ByteFormatter.format(item.sizeBytes)} · ${item.reason}", style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { previewItem = null }) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
private fun CandidatePreviewCard(
    item: CleanCandidate,
    onToggle: () -> Unit,
    onProtect: () -> Unit,
    onPreview: () -> Unit
) {
    val categoryColor = when (item.category) {
        ScanCategory.CORPSE -> Color(0xFF009E60)
        ScanCategory.SYSTEM -> Color(0xFF0D9488)
        ScanCategory.DUPLICATE -> Color(0xFF65A30D)
        ScanCategory.MEDIA -> Color(0xFF14B8A6)
    }
    val categoryIcon = when (item.category) {
        ScanCategory.CORPSE -> Icons.Filled.FolderOff
        ScanCategory.SYSTEM -> Icons.Filled.CleaningServices
        ScanCategory.DUPLICATE -> Icons.Filled.ContentCopy
        ScanCategory.MEDIA -> Icons.Filled.PhotoLibrary
    }
    val bg by animateColorAsState(
        targetValue = if (item.isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        label = "card_sel_bg"
    )

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onToggle)
            .testTag("candidate_card_${item.category.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Selection indicator inside 48dp touch area
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (item.isSelected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = if (item.isSelected) "Seleccionado" else "No seleccionado",
                    tint = if (item.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(24.dp)
                )
            }

            if (BlurDetector.isImageFile(item.name) && (item.filePath != null || item.uriString != null)) {
                val model: Any? = item.filePath?.let { File(it) } ?: item.uriString
                AsyncImage(
                    model = model,
                    contentDescription = "Miniatura de ${item.name}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onPreview)
                )
                Spacer(Modifier.width(10.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = categoryIcon,
                        contentDescription = null,
                        tint = categoryColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = item.category.shortLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = categoryColor,
                        fontWeight = FontWeight.Bold
                    )
                    if (item.isOriginalInGroup) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SparkLime.copy(alpha = 0.35f)
                        ) {
                            Text(
                                text = "ORIGINAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF1F3B00),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (item.subTag != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = categoryColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = item.subTag.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = categoryColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (item.isDemoSandbox) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "PRUEBA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.displayPath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ByteFormatter.format(item.sizeBytes),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• ${item.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                item.sha256Prefix?.let { prefix ->
                    Text(
                        text = "SHA-256: $prefix…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            // One-tap protect to Whitelist
            IconButton(
                onClick = onProtect,
                modifier = Modifier.testTag("protect_candidate_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "Proteger en lista de exclusión",
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SpotlessEmptyState(
    filter: ScanCategory?,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "spotless_float")
    val scale by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spotless_scale"
    )
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_all_clean_1798615067468)
    } else null

    Column(
        modifier = modifier.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AsyncImage(
            model = R.drawable.img_all_clean_1798615067468,
            contentDescription = "Almacenamiento limpio",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(164.dp)
                .scale(scale)
                .clip(CircleShape)
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (filter == null) "¡Todo reluciente!" else "Sin elementos en ${filter.label}",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "No se encontraron archivos para limpiar en las carpetas analizadas.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onRescan,
            shape = RoundedCornerShape(50),
            modifier = Modifier.testTag("empty_rescan_button")
        ) {
            Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Reescanear")
        }
    }
}
