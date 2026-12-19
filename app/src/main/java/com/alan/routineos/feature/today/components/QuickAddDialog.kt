package com.alan.routineos.feature.today.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.domain.model.DailyInstanceRole
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

import androidx.compose.ui.draw.scale

private enum class QuickPickingType { START, END, REMINDER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddDialog(
    onConfirm: (String, DailyInstanceRole, Int?, Int?, Long?, Boolean, Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    
    // Primary Role Selection: Tarea, Actividad, Recordatorio
    var selectedRole by remember { mutableStateOf(DailyInstanceRole.TASK) }

    // Alarm vs Notification Mode (Explicitly opt-in for activities/tasks, default for pure reminders)
    var isAlarmEnabled by remember(selectedRole) {
        mutableStateOf(selectedRole == DailyInstanceRole.REMINDER)
    }
    var reminderRelMinutes by remember { mutableIntStateOf(10) }

    // Activity Timing Mode: 0 = Ahora, 1 = Horario, 2 = Flexible
    var activityMode by remember { mutableIntStateOf(0) }

    // Task Timing Mode: 0 = Pendiente (sin hora), 1 = Con hora
    var taskMode by remember { mutableIntStateOf(0) }

    // Time States (in minutes from midnight)
    val currentNowMinutes = remember {
        val now = LocalTime.now()
        now.hour * 60 + now.minute
    }
    var startTimeMinutes by remember { mutableStateOf<Int?>(null) }
    var endTimeMinutes by remember { mutableStateOf<Int?>(null) }
    var reminderTimeMinutes by remember { mutableStateOf(currentNowMinutes + 15) }

    // Deadline State
    var deadlineMillis by remember { mutableStateOf<Long?>(null) }
    var showDeadlinePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()

    // Time Picker State
    var pickingType by remember { mutableStateOf<QuickPickingType?>(null) }
    val timePickerState = rememberTimePickerState()
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val accentColor = when (selectedRole) {
        DailyInstanceRole.TASK -> RoutineTheme.colors.roleTask
        DailyInstanceRole.ACTIVITY -> RoutineTheme.colors.roleEvent
        DailyInstanceRole.REMINDER -> RoutineTheme.colors.roleReminder
    }

    if (showDeadlinePicker) {
        DatePickerDialog(
            onDismissRequest = { showDeadlinePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    deadlineMillis = datePickerState.selectedDateMillis
                    showDeadlinePicker = false
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeadlinePicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            shape = RoutineTheme.shapes.large,
            color = RoutineTheme.colors.surface1,
            border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth()
            ) {
                // HEADER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accentColor.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (selectedRole) {
                                    DailyInstanceRole.TASK -> Icons.Default.CheckCircle
                                    DailyInstanceRole.ACTIVITY -> Icons.Default.FlashOn
                                    DailyInstanceRole.REMINDER -> Icons.Default.Notifications
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Creación Rápida",
                            style = RoutineTheme.typography.headlineMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = RoutineTheme.colors.onSurface
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, null, tint = RoutineTheme.colors.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // ROLE SELECTOR TABS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .background(RoutineTheme.colors.surface2, RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QuickRoleTab(
                        label = "Tarea",
                        icon = Icons.Default.CheckCircle,
                        isSelected = selectedRole == DailyInstanceRole.TASK,
                        color = RoutineTheme.colors.roleTask,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedRole = DailyInstanceRole.TASK }
                    )
                    QuickRoleTab(
                        label = "Actividad",
                        icon = Icons.Default.FlashOn,
                        isSelected = selectedRole == DailyInstanceRole.ACTIVITY,
                        color = RoutineTheme.colors.roleEvent,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedRole = DailyInstanceRole.ACTIVITY }
                    )
                    QuickRoleTab(
                        label = "Recordatorio",
                        icon = Icons.Default.Notifications,
                        isSelected = selectedRole == DailyInstanceRole.REMINDER,
                        color = RoutineTheme.colors.roleReminder,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedRole = DailyInstanceRole.REMINDER }
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // INPUT
                val inputPlaceholder = when (selectedRole) {
                    DailyInstanceRole.TASK -> "¿Qué tarea vas a realizar?"
                    DailyInstanceRole.ACTIVITY -> "¿Qué actividad vas a realizar?"
                    DailyInstanceRole.REMINDER -> "¿Qué necesitas recordar?"
                }

                TextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { 
                        Text(
                            inputPlaceholder,
                            color = RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.5f),
                            fontSize = 16.sp
                        ) 
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = accentColor,
                        unfocusedIndicatorColor = RoutineTheme.colors.border.copy(alpha = 0.3f),
                        cursorColor = accentColor,
                        focusedTextColor = RoutineTheme.colors.onSurface,
                        unfocusedTextColor = RoutineTheme.colors.onSurface
                    ),
                    textStyle = RoutineTheme.typography.headlineMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                // ROLE-SPECIFIC SCHEDULING CONTROLS
                when (selectedRole) {
                    DailyInstanceRole.ACTIVITY -> {
                        // Modes: AHORA, HORARIO, SIN HORA
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .background(RoutineTheme.colors.surface2, RoundedCornerShape(10.dp))
                                .padding(3.dp)
                        ) {
                            SelectorOption(
                                label = "AHORA",
                                isSelected = activityMode == 0,
                                modifier = Modifier.weight(1f),
                                onClick = { activityMode = 0 }
                            )
                            SelectorOption(
                                label = "HORARIO",
                                isSelected = activityMode == 1,
                                modifier = Modifier.weight(1f),
                                onClick = { 
                                    activityMode = 1
                                    if (startTimeMinutes == null) pickingType = QuickPickingType.START
                                }
                            )
                            SelectorOption(
                                label = "SIN HORA",
                                isSelected = activityMode == 2,
                                modifier = Modifier.weight(1f),
                                onClick = { activityMode = 2 }
                            )
                        }

                        if (activityMode == 1) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                TimeSelectionLink(
                                    label = startTimeMinutes?.let { formatTimeFromMinutes(it) } ?: "Inicio",
                                    isSelected = pickingType == QuickPickingType.START,
                                    accentColor = accentColor,
                                    onClick = { pickingType = QuickPickingType.START }
                                )
                                
                                Text(
                                    text = "-",
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    color = RoutineTheme.colors.onSurfaceVariant
                                )

                                TimeSelectionLink(
                                    label = endTimeMinutes?.let { formatTimeFromMinutes(it) } ?: "Fin",
                                    isSelected = pickingType == QuickPickingType.END,
                                    accentColor = accentColor,
                                    onClick = { pickingType = QuickPickingType.END }
                                )
                            }
                            
                            if (errorMessage != null) {
                                Text(
                                    text = errorMessage!!,
                                    style = RoutineTheme.typography.labelCaps.copy(fontSize = 10.sp),
                                    color = RoutineTheme.colors.error,
                                    modifier = Modifier.padding(top = 6.dp).align(Alignment.CenterHorizontally)
                                )
                            }
                        } else if (activityMode == 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Comienza ahora mismo (${formatTimeFromMinutes(currentNowMinutes)}) con duración de 30 min",
                                style = RoutineTheme.typography.labelCaps.copy(fontSize = 10.sp),
                                color = RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }

                        if (activityMode != 2) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isAlarmEnabled) RoutineTheme.colors.roleReminder.copy(alpha = 0.15f) else RoutineTheme.colors.surface2)
                                    .border(
                                        1.dp,
                                        if (isAlarmEnabled) RoutineTheme.colors.roleReminder.copy(alpha = 0.4f) else RoutineTheme.colors.border.copy(alpha = 0.25f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { isAlarmEnabled = !isAlarmEnabled }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Alarm,
                                        contentDescription = null,
                                        tint = if (isAlarmEnabled) RoutineTheme.colors.roleReminder else RoutineTheme.colors.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isAlarmEnabled) "Alarma sonora: ACTIVA" else "Alarma sonora: INACTIVA",
                                        style = RoutineTheme.typography.labelCaps.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (isAlarmEnabled) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isAlarmEnabled) RoutineTheme.colors.roleReminder else RoutineTheme.colors.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (isAlarmEnabled) "ON" else "+ ALARMA",
                                    style = RoutineTheme.typography.labelCaps.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = if (isAlarmEnabled) RoutineTheme.colors.roleReminder else RoutineTheme.colors.primary
                                )
                            }
                        }
                    }

                    DailyInstanceRole.TASK -> {
                        // Modes: PENDIENTE, CON HORA
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .background(RoutineTheme.colors.surface2, RoundedCornerShape(10.dp))
                                .padding(3.dp)
                        ) {
                            SelectorOption(
                                label = "PENDIENTE (HOY)",
                                isSelected = taskMode == 0,
                                modifier = Modifier.weight(1f),
                                onClick = { 
                                    taskMode = 0
                                    startTimeMinutes = null
                                }
                            )
                            SelectorOption(
                                label = "CON HORA",
                                isSelected = taskMode == 1,
                                modifier = Modifier.weight(1f),
                                onClick = { 
                                    taskMode = 1
                                    if (startTimeMinutes == null) pickingType = QuickPickingType.START
                                }
                            )
                        }

                        if (taskMode == 1) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Schedule, null, tint = accentColor, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                TimeSelectionLink(
                                    label = startTimeMinutes?.let { formatTimeFromMinutes(it) } ?: "Elegir hora",
                                    isSelected = pickingType == QuickPickingType.START,
                                    accentColor = accentColor,
                                    onClick = { pickingType = QuickPickingType.START }
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isAlarmEnabled) RoutineTheme.colors.roleReminder.copy(alpha = 0.15f) else RoutineTheme.colors.surface2)
                                    .border(
                                        1.dp,
                                        if (isAlarmEnabled) RoutineTheme.colors.roleReminder.copy(alpha = 0.4f) else RoutineTheme.colors.border.copy(alpha = 0.25f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { isAlarmEnabled = !isAlarmEnabled }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Alarm,
                                        contentDescription = null,
                                        tint = if (isAlarmEnabled) RoutineTheme.colors.roleReminder else RoutineTheme.colors.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isAlarmEnabled) "Alarma sonora: ACTIVA" else "Alarma sonora: INACTIVA",
                                        style = RoutineTheme.typography.labelCaps.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (isAlarmEnabled) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isAlarmEnabled) RoutineTheme.colors.roleReminder else RoutineTheme.colors.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (isAlarmEnabled) "ON" else "+ ALARMA",
                                    style = RoutineTheme.typography.labelCaps.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = if (isAlarmEnabled) RoutineTheme.colors.roleReminder else RoutineTheme.colors.primary
                                )
                            }
                        }
                    }

                    DailyInstanceRole.REMINDER -> {
                        // Reminder Time with Quick Pills
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Notifications, null, tint = accentColor, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Aviso a las ${formatTimeFromMinutes(reminderTimeMinutes)}",
                                        style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                        color = accentColor
                                    )
                                }

                                TextButton(
                                    onClick = { pickingType = QuickPickingType.REMINDER },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text(
                                        "Cambiar hora",
                                        style = RoutineTheme.typography.labelCaps.copy(fontSize = 10.sp, color = accentColor)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QuickReminderChip(
                                    label = "+15 min",
                                    onClick = { reminderTimeMinutes = (currentNowMinutes + 15) % 1440 },
                                    accentColor = accentColor
                                )
                                QuickReminderChip(
                                    label = "+30 min",
                                    onClick = { reminderTimeMinutes = (currentNowMinutes + 30) % 1440 },
                                    accentColor = accentColor
                                )
                                QuickReminderChip(
                                    label = "+1 hora",
                                    onClick = { reminderTimeMinutes = (currentNowMinutes + 60) % 1440 },
                                    accentColor = accentColor
                                )
                                QuickReminderChip(
                                    label = "Mañana 09:00",
                                    onClick = { reminderTimeMinutes = 9 * 60 },
                                    accentColor = accentColor
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isAlarmEnabled) RoutineTheme.colors.roleReminder.copy(alpha = 0.15f) else RoutineTheme.colors.surface2)
                                    .border(
                                        1.dp,
                                        if (isAlarmEnabled) RoutineTheme.colors.roleReminder.copy(alpha = 0.4f) else RoutineTheme.colors.border.copy(alpha = 0.25f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { isAlarmEnabled = !isAlarmEnabled }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Alarm,
                                        contentDescription = null,
                                        tint = if (isAlarmEnabled) RoutineTheme.colors.roleReminder else RoutineTheme.colors.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isAlarmEnabled) "Alarma sonora: ACTIVA" else "Alarma sonora: INACTIVA",
                                        style = RoutineTheme.typography.labelCaps.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (isAlarmEnabled) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isAlarmEnabled) RoutineTheme.colors.roleReminder else RoutineTheme.colors.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (isAlarmEnabled) "ON" else "+ ALARMA",
                                    style = RoutineTheme.typography.labelCaps.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = if (isAlarmEnabled) RoutineTheme.colors.roleReminder else RoutineTheme.colors.primary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // DEADLINE PICKER ROW (Clean Spanish without buzzwords)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (deadlineMillis == null) {
                        Surface(
                            onClick = { showDeadlinePicker = true },
                            shape = RoutineTheme.shapes.pill,
                            color = RoutineTheme.colors.surface2,
                            border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CalendarToday, null, tint = RoutineTheme.colors.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "+ Añadir fecha límite",
                                    style = RoutineTheme.typography.labelCaps.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = RoutineTheme.colors.onSurface
                                )
                            }
                        }
                    } else {
                        val dateText = Instant.ofEpochMilli(deadlineMillis!!)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                            .toString()
                        Surface(
                            shape = RoutineTheme.shapes.pill,
                            color = RoutineTheme.colors.warning.copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.warning.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Vence: $dateText",
                                    style = RoutineTheme.typography.labelCaps.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = RoutineTheme.colors.warning
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "✕",
                                    style = RoutineTheme.typography.labelCaps.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = RoutineTheme.colors.warning,
                                    modifier = Modifier.clickable { deadlineMillis = null }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // PRIMARY ACTION
                val buttonText = when (selectedRole) {
                    DailyInstanceRole.TASK -> "Crear Tarea"
                    DailyInstanceRole.ACTIVITY -> if (activityMode == 0) "Iniciar Actividad Ahora" else "Crear Actividad"
                    DailyInstanceRole.REMINDER -> "Guardar Recordatorio"
                }

                val isButtonEnabled = text.isNotBlank() && when (selectedRole) {
                    DailyInstanceRole.ACTIVITY -> activityMode != 1 || startTimeMinutes != null
                    DailyInstanceRole.TASK -> true
                    DailyInstanceRole.REMINDER -> true
                }

                Button(
                    onClick = { 
                        val (start, end) = when (selectedRole) {
                            DailyInstanceRole.ACTIVITY -> when (activityMode) {
                                0 -> null to null // Auto now
                                1 -> startTimeMinutes to endTimeMinutes
                                else -> null to null // Sin hora
                            }
                            DailyInstanceRole.TASK -> when (taskMode) {
                                1 -> startTimeMinutes to null
                                else -> null to null
                            }
                            DailyInstanceRole.REMINDER -> reminderTimeMinutes to null
                        }
                        val rel = if (selectedRole == DailyInstanceRole.REMINDER) null else reminderRelMinutes
                        onConfirm(text, selectedRole, start, end, deadlineMillis, isAlarmEnabled, rel) 
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = if (selectedRole == DailyInstanceRole.TASK) Color.White else Color.Black
                    ),
                    enabled = isButtonEnabled
                ) {
                    Text(
                        buttonText,
                        style = RoutineTheme.typography.bodyBase.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // CANCEL LINK
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDismiss() }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "CANCELAR",
                        style = RoutineTheme.typography.labelCaps.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = RoutineTheme.colors.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (pickingType != null) {
        TimePickerDialog(
            onDismissRequest = { 
                pickingType = null 
                errorMessage = null
            },
            confirmButton = {
                TextButton(onClick = {
                    val minutes = timePickerState.hour * 60 + timePickerState.minute
                    when (pickingType) {
                        QuickPickingType.START -> {
                            startTimeMinutes = minutes
                            if (endTimeMinutes != null && minutes >= endTimeMinutes!!) {
                                endTimeMinutes = null
                            }
                            errorMessage = null
                            pickingType = null
                        }
                        QuickPickingType.END -> {
                            if (startTimeMinutes != null && minutes <= startTimeMinutes!!) {
                                errorMessage = "La hora de fin debe ser posterior al inicio"
                            } else {
                                endTimeMinutes = minutes
                                errorMessage = null
                                pickingType = null
                            }
                        }
                        QuickPickingType.REMINDER -> {
                            reminderTimeMinutes = minutes
                            errorMessage = null
                            pickingType = null
                        }
                        null -> {}
                    }
                }) { Text("OK") }
            }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state = timePickerState)
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = RoutineTheme.colors.error,
                        style = RoutineTheme.typography.labelCaps.copy(fontSize = 11.sp),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickRoleTab(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) color.copy(alpha = 0.18f) else Color.Transparent
    val contentColor = if (isSelected) color else RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.7f)
    val borderModifier = if (isSelected) Modifier.border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(10.dp)) else Modifier

    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
            .then(borderModifier)
            .clickable { onClick() }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, modifier = Modifier.size(14.dp), tint = contentColor)
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = RoutineTheme.typography.labelCaps.copy(
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = contentColor
        )
    }
}

@Composable
private fun QuickReminderChip(
    label: String,
    onClick: () -> Unit,
    accentColor: Color
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = RoutineTheme.colors.surface2,
        border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.3f))
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = RoutineTheme.typography.labelCaps.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = RoutineTheme.colors.onSurface
        )
    }
}

@Composable
private fun TimeSelectionLink(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) accentColor.copy(alpha = 0.15f) else RoutineTheme.colors.surface2,
        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, accentColor) else null
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = RoutineTheme.typography.dataLarge.copy(
                fontSize = 15.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isSelected) accentColor else RoutineTheme.colors.onSurface
        )
    }
}

@Composable
private fun SelectorOption(
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) RoutineTheme.colors.surface1 else Color.Transparent
    val contentColor = if (isSelected) RoutineTheme.colors.onSurface else RoutineTheme.colors.onSurfaceVariant
    
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = RoutineTheme.typography.labelCaps.copy(
                fontSize = 9.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = contentColor
        )
    }
}

private fun formatTimeFromMinutes(minutes: Int): String {
    val h = (minutes / 60) % 24
    val m = minutes % 60
    return "%02d:%02d".format(h, m)
}

@Composable
fun TimePickerDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        containerColor = containerColor,
        text = content
    )
}
