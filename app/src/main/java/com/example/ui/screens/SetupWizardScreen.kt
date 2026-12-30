package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CleanerSettings
import com.example.data.model.CapabilityStatus

private data class SetupHelpTopic(
    val title: String,
    val message: String
)

/**
 * Asistente inicial de privacidad y configuración de accesos de VerdeClean:
 * 0 -> Privacidad
 * 1 -> Bienvenida / Configuración
 * 2 -> Acceso y permisos (Notificaciones, Shizuku, Root, Accesibilidad)
 */
@Composable
fun SetupWizardScreen(
    settings: CleanerSettings,
    capabilities: CapabilityStatus,
    initialStep: Int = 0,
    onUpdateSettings: ((CleanerSettings) -> CleanerSettings) -> Unit,
    onConnectShizuku: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onComplete: () -> Unit,
    onDismissIncomplete: () -> Unit
) {
    val context = LocalContext.current
    var step by rememberSaveable(initialStep) { mutableIntStateOf(initialStep.coerceIn(0, 2)) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var helpTopic by remember { mutableStateOf<SetupHelpTopic?>(null) }

    val areNotificationsGranted = remember(capabilities.androidVersion, settings.notificationsChoice) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
                .getOrDefault(true)
        }
    }
    var notifGrantedLocal by remember { mutableStateOf(areNotificationsGranted) }

    LaunchedEffect(areNotificationsGranted, capabilities.accessibilityEnabled) {
        notifGrantedLocal = areNotificationsGranted
        if (areNotificationsGranted && settings.notificationsChoice == CleanerSettings.CHOICE_UNSET) {
            onUpdateSettings { it.copy(notificationsChoice = CleanerSettings.CHOICE_ENABLED) }
        }
        if (capabilities.accessibilityEnabled && settings.accessibilityChoice != CleanerSettings.CHOICE_ENABLED) {
            onUpdateSettings { it.copy(accessibilityChoice = CleanerSettings.CHOICE_ENABLED) }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGrantedLocal = granted
        onUpdateSettings {
            it.copy(
                notificationsChoice = if (granted) CleanerSettings.CHOICE_ENABLED
                else CleanerSettings.CHOICE_DECLINED
            )
        }
    }

    BackHandler {
        when {
            step > 0 -> step -= 1
            else -> onDismissIncomplete()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "setup_wizard_step",
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) { currentStep ->
                when (currentStep) {
                    0 -> PrivacyStep(
                        allowImportantMessages = settings.allowImportantMessages,
                        onToggleMessages = { enabled ->
                            onUpdateSettings { it.copy(allowImportantMessages = enabled) }
                        },
                        onOpenPolicy = { showPrivacyDialog = true },
                        onContinue = {
                            onUpdateSettings { it.copy(privacyAccepted = true) }
                            step = 1
                        }
                    )

                    1 -> WelcomeConfigStep(
                        showGuidedTours = settings.showGuidedTours,
                        onToggleGuidedTours = { enabled ->
                            onUpdateSettings { it.copy(showGuidedTours = enabled) }
                        },
                        onContinue = { step = 2 }
                    )

                    else -> PermissionsStep(
                        settings = settings,
                        capabilities = capabilities,
                        notificationsGranted = notifGrantedLocal,
                        onClose = onDismissIncomplete,
                        onShowHelp = { helpTopic = it },
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                                    .onFailure { runCatching { context.startActivity(fallback) } }
                                onUpdateSettings { it.copy(notificationsChoice = CleanerSettings.CHOICE_ENABLED) }
                            }
                        },
                        onSelectShizuku = { enabled ->
                            onUpdateSettings {
                                it.copy(
                                    useShizukuAccess = if (enabled) CleanerSettings.CHOICE_ENABLED
                                    else CleanerSettings.CHOICE_DISABLED
                                )
                            }
                        },
                        onConnectShizuku = onConnectShizuku,
                        onSelectRoot = { enabled ->
                            onUpdateSettings {
                                it.copy(
                                    useRootAccess = if (enabled) CleanerSettings.CHOICE_ENABLED
                                    else CleanerSettings.CHOICE_DISABLED
                                )
                            }
                        },
                        onEnableAccessibility = {
                            onUpdateSettings { it.copy(accessibilityChoice = CleanerSettings.CHOICE_ENABLED) }
                            onOpenAccessibilitySettings()
                        },
                        onDeclineAccessibility = {
                            onUpdateSettings { it.copy(accessibilityChoice = CleanerSettings.CHOICE_DECLINED) }
                        },
                        onFinish = {
                            val updatedSetupDone = settings.isFullyConfigured
                            onUpdateSettings { current ->
                                current.copy(
                                    privacyAccepted = true,
                                    setupCompleted = current.isFullyConfigured || updatedSetupDone,
                                    setupBannerDismissed = current.isFullyConfigured || updatedSetupDone
                                )
                            }
                            onComplete()
                        }
                    )
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Política de privacidad") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "VerdeClean procesa todo localmente en tu dispositivo. No contiene anuncios, no integra rastreadores externos y nunca vende ni sube tus archivos o información personal.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Notificaciones: solo para avisarte del resultado de tareas largas o limpiezas programadas.\n" +
                            "• Shizuku (opcional): permite ejecutar acciones avanzadas de mantenimiento (como ART Dexopt o fstrim) sin root.\n" +
                            "• Acceso root (opcional): solo tiene efecto si tu dispositivo fue rooteado manualmente.\n" +
                            "• Servicio de accesibilidad (opcional): automatiza pulsaciones de «Limpiar caché» dentro de Ajustes del sistema. Siempre muestra un indicador visible y cancelable, y nunca recopila información de pantalla.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyDialog = false },
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Entendido")
                }
            }
        )
    }

    helpTopic?.let { topic ->
        AlertDialog(
            onDismissRequest = { helpTopic = null },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.HelpOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(topic.title) },
            text = { Text(topic.message, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { helpTopic = null }) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
private fun PrivacyStep(
    allowImportantMessages: Boolean,
    onToggleMessages: (Boolean) -> Unit,
    onOpenPolicy: () -> Unit,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            WizardEmblem()
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Privacidad",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "VerdeClean no tiene anuncios y no vende los datos de los usuarios.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(26.dp))
            Button(
                onClick = onOpenPolicy,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("setup_privacy_policy_button")
            ) {
                Text("Política de privacidad", style = MaterialTheme.typography.labelLarge)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onToggleMessages(!allowImportantMessages) }
                .padding(horizontal = 4.dp, vertical = 12.dp)
                .testTag("setup_important_messages_row"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Mensajes importantes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Permitir que VerdeClean muestre avisos importantes y novedades locales.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = allowImportantMessages,
                onCheckedChange = onToggleMessages,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                )
            )
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .navigationBarsPadding()
                .testTag("setup_privacy_continue_button")
        ) {
            Text("Continuar", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun WelcomeConfigStep(
    showGuidedTours: Boolean,
    onToggleGuidedTours: (Boolean) -> Unit,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            WizardEmblem()
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Configuración",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "VerdeClean buscará en todas las áreas de datos accesibles.\n" +
                    "Lo que es accesible depende de tu dispositivo, la versión de Android y los permisos otorgados.\n" +
                    "Los valores predeterminados están configurados para ser seguros y equilibrados para la mayoría de los usuarios.\n" +
                    "Para resultados más detallados, visita la configuración de cada herramienta y ajústala a tu gusto.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Comienza a usar VerdeClean configurando el acceso.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onToggleGuidedTours(!showGuidedTours) }
                .padding(horizontal = 4.dp, vertical = 12.dp)
                .testTag("setup_guided_tours_row"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Lightbulb,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Mostrar tours guiados",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Un tour guiado rápido de cada función al abrirla.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = showGuidedTours,
                onCheckedChange = onToggleGuidedTours,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                )
            )
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .navigationBarsPadding()
                .testTag("setup_welcome_continue_button")
        ) {
            Text("Configurar acceso", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun PermissionsStep(
    settings: CleanerSettings,
    capabilities: CapabilityStatus,
    notificationsGranted: Boolean,
    onClose: () -> Unit,
    onShowHelp: (SetupHelpTopic) -> Unit,
    onRequestNotifications: () -> Unit,
    onSelectShizuku: (Boolean) -> Unit,
    onConnectShizuku: () -> Unit,
    onSelectRoot: (Boolean) -> Unit,
    onEnableAccessibility: () -> Unit,
    onDeclineAccessibility: () -> Unit,
    onFinish: () -> Unit
) {
    val shizukuStatusText = when {
        capabilities.shizukuPermissionGranted -> "Conectado"
        capabilities.shizukuRunning -> "Listo para conectar"
        capabilities.shizukuInstalled -> "Instalado · sin iniciar"
        else -> "No instalado"
    }
    val shizukuButtonText = when {
        capabilities.shizukuPermissionGranted -> "Conectado"
        capabilities.shizukuRunning -> "Conectar"
        capabilities.shizukuInstalled -> "Abrir"
        else -> "Instalar"
    }

    val a11yActive = capabilities.accessibilityEnabled

    Column(modifier = Modifier.fillMaxSize()) {
        // Top bar matching setup screen: X close button + title
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("setup_permissions_close_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cerrar configuración por ahora",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Configuración",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Notificaciones
            SetupPermissionCard(
                icon = Icons.Outlined.Notifications,
                title = "Notificaciones",
                onHelpClick = {
                    onShowHelp(
                        SetupHelpTopic(
                            title = "Notificaciones",
                            message = "Permiten mostrar el resultado de limpiezas programadas en segundo plano y avisos importantes de VerdeClean. Puedes desactivarlas cuando quieras en Ajustes de Android."
                        )
                    )
                }
            ) {
                Text(
                    text = "VerdeClean puede usar notificaciones para informarte sobre tareas en curso o eventos importantes, p. ej. cuando se haya completado una limpieza programada.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                if (notificationsGranted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Acceso concedido",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Button(
                        onClick = onRequestNotifications,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("setup_notifications_allow_button")
                    ) {
                        Text("Permitir el acceso", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Las notificaciones se usan moderadamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 2. Acceso ADB / Shizuku
            SetupPermissionCard(
                icon = Icons.Outlined.Shield,
                title = "Acceso Shizuku (ADB)",
                onHelpClick = {
                    onShowHelp(
                        SetupHelpTopic(
                            title = "Acceso Shizuku",
                            message = "Shizuku permite ejecutar tareas avanzadas de mantenimiento (como ART Dexopt, trimming fstrim y control de WakeLocks) usando privilegios ADB sin necesidad de root."
                        )
                    )
                }
            ) {
                Text(
                    text = "¿Debería VerdeClean usar acceso Shizuku si está disponible? Esto permite mejorar los resultados y habilitar funciones avanzadas sin root.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                SetupRadioOption(
                    selected = settings.useShizukuAccess == CleanerSettings.CHOICE_ENABLED,
                    label = "Intentar usar acceso Shizuku",
                    onClick = { onSelectShizuku(true) },
                    testTag = "setup_shizuku_enable_radio"
                )
                SetupRadioOption(
                    selected = settings.useShizukuAccess == CleanerSettings.CHOICE_DISABLED,
                    label = "No usar acceso Shizuku",
                    onClick = { onSelectShizuku(false) },
                    testTag = "setup_shizuku_disable_radio"
                )
                if (settings.useShizukuAccess == CleanerSettings.CHOICE_ENABLED) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Terminal,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = shizukuStatusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (!capabilities.shizukuPermissionGranted) {
                                TextButton(
                                    onClick = onConnectShizuku,
                                    modifier = Modifier.testTag("setup_shizuku_connect_button")
                                ) {
                                    Text(shizukuButtonText)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Esta configuración no tiene efecto a menos que Shizuku esté configurado en tu dispositivo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 3. Acceso root
            SetupPermissionCard(
                icon = Icons.Outlined.AdminPanelSettings,
                title = "Acceso root",
                onHelpClick = {
                    onShowHelp(
                        SetupHelpTopic(
                            title = "Acceso root",
                            message = "Si tu dispositivo está rooteado, VerdeClean puede habilitar filtros adicionales en Ajustes para revisar rutas protegidas del sistema. Si no rooteaste tu teléfono, elige «No rooteé mi dispositivo»."
                        )
                    )
                }
            ) {
                Text(
                    text = "¿Debería VerdeClean usar acceso root si está disponible? El acceso root puede usarse para verificar carpetas adicionales del sistema y datos privados de aplicaciones.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                SetupRadioOption(
                    selected = settings.useRootAccess == CleanerSettings.CHOICE_ENABLED,
                    label = "Usar acceso root",
                    onClick = { onSelectRoot(true) },
                    testTag = "setup_root_enable_radio"
                )
                SetupRadioOption(
                    selected = settings.useRootAccess == CleanerSettings.CHOICE_DISABLED,
                    label = "No rooteé mi dispositivo",
                    onClick = { onSelectRoot(false) },
                    testTag = "setup_root_disable_radio"
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (capabilities.rootBinaryFound) {
                        "Binario root detectado en este dispositivo."
                    } else {
                        "Solo disponible en dispositivos rooteados. Si no hiciste esta modificación, esta configuración no tiene efecto."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 4. Servicio de accesibilidad
            SetupPermissionCard(
                icon = Icons.Outlined.AccessibilityNew,
                title = "Servicio de accesibilidad",
                onHelpClick = {
                    onShowHelp(
                        SetupHelpTopic(
                            title = "Servicio de accesibilidad",
                            message = "Android no permite limpiar la caché de otras apps directamente sin root. Con tu consentimiento, el servicio automatiza tocar «Limpiar caché» en la pantalla de información de cada app. Nunca lee ni envía datos personales."
                        )
                    )
                }
            ) {
                Text(
                    text = "El servicio de accesibilidad permite a VerdeClean interactuar con tu pantalla y automatizar acciones tediosas, p. ej. tocar \"Limpiar caché\" en múltiples pantallas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "VerdeClean no usará el servicio de accesibilidad sin tu consentimiento, siempre mostrará un indicador prominente (cancelable) mientras esté activo y no lo usará para recopilar información.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                if (a11yActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Servicio habilitado",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Button(
                        onClick = onEnableAccessibility,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("setup_a11y_enable_button")
                    ) {
                        Text(
                            text = "Habilitar servicio y otorgar acceso",
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onDeclineAccessibility,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (settings.accessibilityChoice == CleanerSettings.CHOICE_DECLINED) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("setup_a11y_decline_button")
                    ) {
                        Text(
                            text = if (settings.accessibilityChoice == CleanerSettings.CHOICE_DECLINED) {
                                "No usar servicio (seleccionado)"
                            } else {
                                "No usar servicio de accesibilidad"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Si cambias de opinión, puedes volver a modificar esta opción entrando en Ajustes → Configuración.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(8.dp))
        }

        // Bottom CTA to finish setup (if incomplete, banner appears on Home)
        Surface(
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onFinish,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("setup_finish_button")
                ) {
                    Text(
                        text = if (settings.isFullyConfigured) "Finalizar configuración" else "Continuar a Inicio",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupPermissionCard(
    icon: ImageVector,
    title: String,
    onHelpClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onHelpClick) {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = "Ayuda sobre $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun SetupRadioOption(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun WizardEmblem() {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_all_clean_1798615067468)
    } else null

    AsyncImage(
        model = R.drawable.img_all_clean_1798615067468,
        contentDescription = "Emblema VerdeClean",
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(116.dp)
            .clip(CircleShape)
    )
}
