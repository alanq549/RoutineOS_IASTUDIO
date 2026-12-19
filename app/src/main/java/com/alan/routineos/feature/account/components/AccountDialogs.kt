package com.alan.routineos.feature.account.components

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.feature.account.model.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileSheet(
    profile: UserProfile,
    bio: String,
    onSave: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(profile.name) }
    var email by remember { mutableStateOf(profile.email) }
    var currentBio by remember { mutableStateOf(bio) }
    var selectedIcon by remember { mutableStateOf(profile.avatarIcon) }

    val iconOptions = listOf(
        "google" to "Google",
        "person" to "Perfil",
        "bolt" to "Energía",
        "code" to "Código",
        "terminal" to "Terminal",
        "rocket" to "Enfoque"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = RoutineTheme.colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "EDITAR PERFIL",
                style = RoutineTheme.typography.codeSm.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = RoutineTheme.colors.primary
            )
            Text(
                text = "Identidad y Avatar",
                style = RoutineTheme.typography.headlineMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = RoutineTheme.colors.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Avatar / Icon Selector + Photo Picker
            val photoPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) {
                    selectedIcon = "custom:$uri"
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AVATAR O ÍCONO",
                    style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, color = RoutineTheme.colors.onSurfaceVariant)
                )
                TextButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = RoutineTheme.colors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (selectedIcon.startsWith("custom:")) "Foto cargada ✓" else "Subir foto",
                        style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = RoutineTheme.colors.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                iconOptions.forEach { (key, label) ->
                    val isSelected = selectedIcon == key
                    Surface(
                        onClick = { selectedIcon = key },
                        color = if (isSelected) RoutineTheme.colors.primary.copy(alpha = 0.16f) else RoutineTheme.colors.surface1,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) RoutineTheme.colors.primary else RoutineTheme.colors.border.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = when (key) {
                                    "google" -> Icons.Default.AccountCircle
                                    "bolt" -> Icons.Default.Bolt
                                    "code" -> Icons.Default.Code
                                    "terminal" -> Icons.Default.Terminal
                                    "rocket" -> Icons.Default.RocketLaunch
                                    else -> Icons.Default.Person
                                },
                                contentDescription = label,
                                tint = if (isSelected) RoutineTheme.colors.primary else RoutineTheme.colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = label,
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                color = if (isSelected) RoutineTheme.colors.primary else RoutineTheme.colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Campo Nombre
            Text(
                text = "NOMBRE",
                style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, color = RoutineTheme.colors.onSurfaceVariant)
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RoutineTheme.colors.primary,
                    unfocusedBorderColor = RoutineTheme.colors.border
                ),
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Campo Email
            Text(
                text = "CORREO ELECTRÓNICO",
                style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, color = RoutineTheme.colors.onSurfaceVariant)
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RoutineTheme.colors.primary,
                    unfocusedBorderColor = RoutineTheme.colors.border
                ),
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Campo Bio / Rol
            Text(
                text = "ENFOQUE / BIOGRAFÍA",
                style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, color = RoutineTheme.colors.onSurfaceVariant)
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = currentBio,
                onValueChange = { currentBio = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RoutineTheme.colors.primary,
                    unfocusedBorderColor = RoutineTheme.colors.border
                ),
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, RoutineTheme.colors.border)
                ) {
                    Text("Cancelar", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold), color = RoutineTheme.colors.onSurfaceVariant)
                }

                Button(
                    onClick = { onSave(name, email, currentBio, selectedIcon) },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoutineTheme.colors.primary,
                        contentColor = RoutineTheme.colors.onPrimary
                    )
                ) {
                    Text("Guardar", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
fun AppearanceDialog(
    currentAccentHex: String,
    onSelectAccent: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        Triple("Verde Esmeralda Neón", "#5AF0B3", Color(0xFF5AF0B3)),
        Triple("Índigo Eléctrico", "#818CF8", Color(0xFF818CF8)),
        Triple("Ámbar Técnico", "#FBBF24", Color(0xFFFBBF24))
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Apariencia y Acento Técnico",
                style = RoutineTheme.typography.headlineMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = RoutineTheme.colors.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Selecciona el acento cromático del protocolo Obsidian:",
                    style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp),
                    color = RoutineTheme.colors.onSurfaceVariant
                )
                options.forEach { (name, hex, color) ->
                    val isSelected = hex.equals(currentAccentHex, ignoreCase = true)
                    Surface(
                        color = if (isSelected) color.copy(alpha = 0.15f) else RoutineTheme.colors.surface2,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isSelected) color else RoutineTheme.colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectAccent(name, hex) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.size(16.dp).background(color, CircleShape))
                            Text(
                                text = name,
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = if (isSelected) color else RoutineTheme.colors.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold), color = RoutineTheme.colors.primary)
            }
        },
        containerColor = RoutineTheme.colors.surface1,
        shape = RoundedCornerShape(12.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    prefs: NotificationPreferences,
    onSave: (NotificationPreferences) -> Unit,
    onSendTestNotification: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var reminders by remember(prefs) { mutableStateOf(prefs.reminderAlarms) }
    var exactStart by remember(prefs) { mutableStateOf(prefs.exactStartAlert) }
    var advanceNotice by remember(prefs) { mutableStateOf(prefs.routineAdvanceNotice) }
    var advanceMinutes by remember(prefs) { mutableStateOf(prefs.advanceNoticeMinutes) }
    var haptic by remember(prefs) { mutableStateOf(prefs.hapticFeedback) }
    var morning by remember(prefs) { mutableStateOf(prefs.morningBriefing) }
    var midday by remember(prefs) { mutableStateOf(prefs.middayCheckIn) }
    var evening by remember(prefs) { mutableStateOf(prefs.eveningReview) }

    fun checkNotificationPerm(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun checkExactAlarmPerm(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun checkFullScreenPerm(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.canUseFullScreenIntent()
    }

    var hasNotifPerm by remember { mutableStateOf(checkNotificationPerm()) }
    var hasExactPerm by remember { mutableStateOf(checkExactAlarmPerm()) }
    var hasFullScreenPerm by remember { mutableStateOf(checkFullScreenPerm()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPerm = checkNotificationPerm()
                hasExactPerm = checkExactAlarmPerm()
                hasFullScreenPerm = checkFullScreenPerm()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = RoutineTheme.colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "NOTIFICACIONES & CHECK-INS",
                style = RoutineTheme.typography.codeSm.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = RoutineTheme.colors.primary
            )
            Text(
                text = "Protocolo de Entrega y Seguimiento",
                style = RoutineTheme.typography.headlineMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = RoutineTheme.colors.onSurface
            )

            // Diagnóstico de permisos del sistema
            val allPermissionsOk = hasNotifPerm && hasExactPerm && hasFullScreenPerm
            Surface(
                color = if (allPermissionsOk) {
                    RoutineTheme.colors.primary.copy(alpha = 0.08f)
                } else {
                    RoutineTheme.colors.warning.copy(alpha = 0.1f)
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (allPermissionsOk) RoutineTheme.colors.primary.copy(alpha = 0.3f)
                    else RoutineTheme.colors.warning.copy(alpha = 0.4f)
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (allPermissionsOk) Icons.Default.Verified else Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = if (allPermissionsOk) RoutineTheme.colors.primary else RoutineTheme.colors.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (allPermissionsOk) "Salud de notificaciones óptima" else "Permisos requeridos para entrega puntual",
                            style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = RoutineTheme.colors.onSurface
                        )
                    }

                    if (!hasNotifPerm) {
                        PermissionStatusActionRow(
                            label = "Permiso de notificaciones",
                            onEnable = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        )
                    }
                    if (!hasExactPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PermissionStatusActionRow(
                            label = "Alarmas e intervalos exactos",
                            onEnable = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        )
                    }
                    if (!hasFullScreenPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        PermissionStatusActionRow(
                            label = "Alarmas sobre pantalla bloqueada",
                            onEnable = {
                                val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        )
                    }
                }
            }

            // Recordatorios y alertas de actividad
            NotificationToggleRow(
                title = "Alarmas de Recordatorios",
                subtitle = "Sonido a la hora exacta configurada en recordatorios",
                checked = reminders,
                onCheckedChange = { reminders = it }
            )

            NotificationToggleRow(
                title = "Alerta al iniciar cada bloque",
                subtitle = "Aviso puntual cuando arranca una rutina o tarea con hora",
                checked = exactStart,
                onCheckedChange = { exactStart = it }
            )

            NotificationToggleRow(
                title = "Aviso anticipado",
                subtitle = "Notificación previa para prepararte antes del inicio",
                checked = advanceNotice,
                onCheckedChange = { advanceNotice = it }
            )

            AnimatedVisibility(visible = advanceNotice) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 10, 15, 30).forEach { mins ->
                        val selected = advanceMinutes == mins
                        FilterChip(
                            selected = selected,
                            onClick = { advanceMinutes = mins },
                            label = {
                                Text(
                                    text = "$mins min",
                                    style = RoutineTheme.typography.codeSm.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoutineTheme.colors.primary.copy(alpha = 0.18f),
                                selectedLabelColor = RoutineTheme.colors.primary
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = RoutineTheme.colors.border.copy(alpha = 0.25f))

            Text(
                text = "CHECK-INS PROACTIVOS",
                style = RoutineTheme.typography.codeSm.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = RoutineTheme.colors.onSurfaceVariant
            )

            NotificationToggleRow(
                title = "Resumen Matutino (08:30)",
                subtitle = "Vista previa de tus bloques de hoy o aviso si tu día está libre",
                checked = morning,
                onCheckedChange = { morning = it }
            )

            NotificationToggleRow(
                title = "Check-in de Mediodía (14:00)",
                subtitle = "Pulso rápido de progreso para no perder el ritmo",
                checked = midday,
                onCheckedChange = { midday = it }
            )

            NotificationToggleRow(
                title = "Cierre Nocturno (21:00)",
                subtitle = "Resumen de pendientes restantes y preparación de mañana",
                checked = evening,
                onCheckedChange = { evening = it }
            )

            NotificationToggleRow(
                title = "Respuesta Háptica / Vibración",
                subtitle = "Vibración en acciones de completado y alarmas",
                checked = haptic,
                onCheckedChange = { haptic = it }
            )

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedButton(
                onClick = onSendTestNotification,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("test_notification_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RoutineTheme.colors.primary.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = RoutineTheme.colors.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Probar notificación ahora",
                    style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold),
                    color = RoutineTheme.colors.primary
                )
            }

            Button(
                onClick = {
                    onSave(
                        NotificationPreferences(
                            reminderAlarms = reminders,
                            exactStartAlert = exactStart,
                            routineAdvanceNotice = advanceNotice,
                            advanceNoticeMinutes = advanceMinutes,
                            hapticFeedback = haptic,
                            morningBriefing = morning,
                            middayCheckIn = midday,
                            eveningReview = evening
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_notification_prefs_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoutineTheme.colors.primary,
                    contentColor = RoutineTheme.colors.onPrimary
                )
            ) {
                Text("Guardar Preferencias", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun PermissionStatusActionRow(
    label: String,
    onEnable: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp),
            color = RoutineTheme.colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onEnable,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Activar",
                style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = RoutineTheme.colors.warning
            )
        }
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = RoutineTheme.colors.onSurface
            )
            Text(
                text = subtitle,
                style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp),
                color = RoutineTheme.colors.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun DataManagementDialog(
    stats: DataStorageStats,
    onExport: () -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Gestión de Datos y Almacenamiento",
                style = RoutineTheme.typography.headlineMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = RoutineTheme.colors.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Telemetría de BD
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RoutineTheme.colors.surfaceContainerLowest, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("MOTOR", style = RoutineTheme.typography.codeSm.copy(fontSize = 9.sp, color = RoutineTheme.colors.onSurfaceVariant))
                        Text(stats.databaseVersion, style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RoutineTheme.colors.onSurface))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("TAMAÑO ESTIMADO", style = RoutineTheme.typography.codeSm.copy(fontSize = 9.sp, color = RoutineTheme.colors.onSurfaceVariant))
                        Text(stats.storageSizeKb, style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RoutineTheme.colors.primary))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Rutinas configuradas:", style = RoutineTheme.typography.bodyBase.copy(fontSize = 12.sp), color = RoutineTheme.colors.onSurfaceVariant)
                    Text("${stats.routinesCount}", style = RoutineTheme.typography.codeSm.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = RoutineTheme.colors.onSurface)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Instancias y eventos:", style = RoutineTheme.typography.bodyBase.copy(fontSize = 12.sp), color = RoutineTheme.colors.onSurfaceVariant)
                    Text("${stats.plannedEventsCount}", style = RoutineTheme.typography.codeSm.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = RoutineTheme.colors.onSurface)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Pendientes en Backlog:", style = RoutineTheme.typography.bodyBase.copy(fontSize = 12.sp), color = RoutineTheme.colors.onSurfaceVariant)
                    Text("${stats.backlogCount}", style = RoutineTheme.typography.codeSm.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = RoutineTheme.colors.onSurface)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoutineTheme.colors.surface2, contentColor = RoutineTheme.colors.primary)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("EXPORTAR RESPALDO JSON", style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold))
                }

                OutlinedButton(
                    onClick = onClearHistory,
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, RoutineTheme.colors.error.copy(alpha = 0.5f))
                ) {
                    Text("PURGAR HISTORIAL COMPLETADO", style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = RoutineTheme.colors.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold), color = RoutineTheme.colors.onSurfaceVariant)
            }
        },
        containerColor = RoutineTheme.colors.surface1,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
fun PrivacyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Privacidad y Soberanía Local",
                style = RoutineTheme.typography.headlineMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = RoutineTheme.colors.onSurface
            )
        },
        text = {
            Text(
                text = "RoutineOS opera con arquitectura Offline-First. Toda tu información de rutinas, registros horarios y pendientes se almacena localmente en la base de datos SQLite (Room) en tu dispositivo.\n\nLa integración con Google Calendar utiliza tokens de solo lectura directos mediante OAuth para proyectar eventos en tiempo real sin almacenar copias en servidores externos.",
                style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = RoutineTheme.colors.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Entendido", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold), color = RoutineTheme.colors.primary)
            }
        },
        containerColor = RoutineTheme.colors.surface1,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
fun AboutDialog(version: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Acerca de RoutineOS",
                style = RoutineTheme.typography.headlineMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = RoutineTheme.colors.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "RoutineOS · Versión $version",
                    style = RoutineTheme.typography.codeSm.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = RoutineTheme.colors.primary
                )
                Text(
                    text = "Sistema operativo de hábitos, planificación y ejecución horaria diseñado con el estándar Obsidian Technical Architecture.\n\nDesarrollado para optimizar el rendimiento cognitivo y eliminar la fricción entre la intención y la acción diaria.",
                    style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = RoutineTheme.colors.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold), color = RoutineTheme.colors.primary)
            }
        },
        containerColor = RoutineTheme.colors.surface1,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
fun LogoutConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "¿Cerrar sesión?",
                style = RoutineTheme.typography.headlineMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = RoutineTheme.colors.onSurface
            )
        },
        text = {
            Text(
                text = "Tus datos locales seguirán a salvo en el dispositivo. Deberás reconectar tus integraciones la próxima vez que inicies sesión.",
                style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp),
                color = RoutineTheme.colors.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = RoutineTheme.colors.error, contentColor = RoutineTheme.colors.onPrimary),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("Cerrar sesión", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold), color = RoutineTheme.colors.onSurfaceVariant)
            }
        },
        containerColor = RoutineTheme.colors.surface1,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
fun AccessibilityDialog(
    isHighContrast: Boolean,
    hapticFeedback: Boolean,
    onToggleHighContrast: (Boolean) -> Unit,
    onToggleHapticFeedback: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var highContrast by remember(isHighContrast) { mutableStateOf(isHighContrast) }
    var haptic by remember(hapticFeedback) { mutableStateOf(hapticFeedback) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "INTERFAZ Y ACCESIBILIDAD",
                    style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                    color = RoutineTheme.colors.primary
                )
                Text(
                    text = "Contraste y Respuesta Háptica",
                    style = RoutineTheme.typography.headlineMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    color = RoutineTheme.colors.onSurface
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Contraste técnico alto",
                            style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = RoutineTheme.colors.onSurface
                        )
                        Text(
                            text = "Refuerza bordes y líneas de tiempo en modo oscuro",
                            style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp),
                            color = RoutineTheme.colors.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = highContrast,
                        onCheckedChange = {
                            highContrast = it
                            onToggleHighContrast(it)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vibración háptica",
                            style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = RoutineTheme.colors.onSurface
                        )
                        Text(
                            text = "Feedback táctil al completar bloques",
                            style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp),
                            color = RoutineTheme.colors.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = haptic,
                        onCheckedChange = {
                            haptic = it
                            onToggleHapticFeedback(it)
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = RoutineTheme.colors.primary, contentColor = RoutineTheme.colors.onPrimary),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("Listo", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold))
            }
        },
        containerColor = RoutineTheme.colors.surface1,
        shape = RoundedCornerShape(12.dp)
    )
}
