package com.alan.routineos.feature.today

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.alan.routineos.core.designsystem.component.RoutineEmptyState
import com.alan.routineos.core.designsystem.component.RoutineScaffold
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.domain.model.DailyInstanceRole
import com.alan.routineos.feature.dashboard.ActivityDetailUiEvent
import com.alan.routineos.feature.planning.EditorRole
import com.alan.routineos.feature.today.components.*
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    uiState: TodayUiState,
    onAction: (String, String) -> Unit,
    onExpandClick: (String) -> Unit,
    onMetadataCaptured: (String, String) -> Unit,
    onCloseCapture: () -> Unit,
    onAddAdHoc: (String, DailyInstanceRole, Int?, Int?, Long?, Boolean, Int?) -> Unit,
    onEditSpontaneous: (String) -> Unit,
    onDismissSpontaneousEditor: () -> Unit,
    onDeleteInstance: (String) -> Unit,
    onUpdateInstanceTitle: (String, String) -> Unit,
    onUpdateInstanceSchedule: (String, Int?, Int?) -> Unit,
    onUpdateInstanceRole: (String, DailyInstanceRole) -> Unit = { _, _ -> },
    onUpdateInstanceReminder: (String, Int?, Int?) -> Unit = { _, _, _ -> },
    onUpdateInstanceAlarm: (String, Boolean, Int?, Int?) -> Unit = { _, _, _, _ -> },
    onConfirmPendingMove: () -> Unit,
    onCancelPendingMove: () -> Unit,
    uiEvent: SharedFlow<ActivityDetailUiEvent>,
    modifier: Modifier = Modifier,
    onNavigateToAccount: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    var showQuickAdd by remember { mutableStateOf(false) }

    val alarmManager = remember { context.getSystemService(Context.ALARM_SERVICE) as AlarmManager }
    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    var canScheduleExact by remember {
        mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms())
    }
    var bannerDismissed by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var userScrollDetected by remember { mutableStateOf(false) }
    var lastScrolledFocusId by remember { mutableStateOf<String?>(null) }

    var moveTargetId by remember { mutableStateOf<String?>(null) }
    val timePickerState = rememberTimePickerState()

    // Auto-scroll logic: only on first load of a focus item or explicit "Now" click
    LaunchedEffect(uiState.focusItemId) {
        if (!userScrollDetected && uiState.focusItemId != null && uiState.focusItemId != lastScrolledFocusId) {
            val index = uiState.timelineItems.indexOfFirst { it.id == uiState.focusItemId }
            if (index != -1) {
                lastScrolledFocusId = uiState.focusItemId
                listState.animateScrollToItem(index + 2)
            }
        }
    }

    LaunchedEffect(uiState.dateText) {
        userScrollDetected = false
        lastScrolledFocusId = null
        canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) userScrollDetected = true
    }

    val showNowButton by remember {
        derivedStateOf {
            val visibleIndices = listState.layoutInfo.visibleItemsInfo.map { it.index }
            val targetIndex = uiState.timelineItems.indexOfFirst { it.id == uiState.focusItemId } + 2
            userScrollDetected && targetIndex != -1 && targetIndex !in visibleIndices
        }
    }

    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        uiEvent.collect { event ->
            if (event is ActivityDetailUiEvent.SchedulingUpsertSuccess) {
                toastMessage = event.message
            }
        }
    }

    if (showQuickAdd) {
        QuickAddDialog(
            onConfirm = { title, role, start, end, deadline, isAlarm, reminderRel ->
                onAddAdHoc(title, role, start, end, deadline, isAlarm, reminderRel)
                showQuickAdd = false
            },
            onDismiss = { showQuickAdd = false }
        )
    }

    if (moveTargetId != null) {
        AlertDialog(
            onDismissRequest = { moveTargetId = null },
            title = { Text("Reprogramar actividad") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val minutes = timePickerState.hour * 60 + timePickerState.minute
                    onAction(moveTargetId!!, "MOVE_CONFIRM:$minutes")
                    moveTargetId = null
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { moveTargetId = null }) { Text("Cancelar") }
            }
        )
    }

    val fadeEdgeHeight = 56.dp

    RoutineScaffold(
        modifier = modifier,
        topBar = {
            TodayHeader(
                dateText = uiState.dateText,
                progress = uiState.progress,
                onNavigateToAccount = onNavigateToAccount
            )
        },
        snackbarHost = {
            com.alan.routineos.core.designsystem.component.RoutineToastHost(
                message = toastMessage,
                onDismiss = { toastMessage = null }
            )
        },
        bottomBar = bottomBar
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            if (uiState.isLoading) {
                com.alan.routineos.core.designsystem.component.TimelineSkeletonList()
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black),
                                    startY = 0f,
                                    endY = fadeEdgeHeight.toPx()
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                        .padding(horizontal = RoutineTheme.spacing.marginMobile),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(RoutineTheme.spacing.md)
                ) {
                    if (!bannerDismissed && (!hasNotificationPermission || !canScheduleExact)) {
                        item {
                            NotificationPermissionHealthBanner(
                                needsNotificationPermission = !hasNotificationPermission,
                                needsExactAlarmPermission = !canScheduleExact,
                                onFixClick = {
                                    if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else if (!canScheduleExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                },
                                onDismiss = { bannerDismissed = true }
                            )
                        }
                    }

                    item {
                        TodayNextActivityCard(
                            activity = uiState.nextActivity,
                            onQuickComplete = { id -> onAction(id, "COMPLETE") }
                        )
                    }

                    val pastCount = uiState.focusItemId?.let { focusId ->
                        uiState.timelineItems.takeWhile { it.id != focusId }.size
                    } ?: 0

                    item { PastBoundaryItem(count = pastCount) }

                    todayTimelineItems(
                        items = uiState.timelineItems,
                        onAction = { id, type ->
                            if (type == "MOVE_REQUEST") {
                                val item = uiState.timelineItems.find { it.id == id }
                                if (item?.isAdHoc == true) onEditSpontaneous(id)
                                else moveTargetId = id
                            } else onAction(id, type)
                        },
                        onExpandClick = onExpandClick
                    )

                    if (uiState.timelineItems.isEmpty() && uiState.nextActivity == null) {
                        item {
                            RoutineEmptyState(
                                title = "Día despejado",
                                description = "Aún no tienes actividades para hoy. Agrega un bloque rápido o revisa tu agenda semanal.",
                                icon = Icons.Default.CalendarToday,
                                actionLabel = "Añadir actividad",
                                onAction = { showQuickAdd = true },
                                modifier = Modifier.padding(top = 24.dp)
                            )
                        }
                    }
                }
            }

            if (showNowButton) {
                SmallFloatingActionButton(
                    onClick = {
                        userScrollDetected = false
                        coroutineScope.launch {
                            val targetIndex = uiState.timelineItems.indexOfFirst { it.id == uiState.focusItemId } + 2
                            if (targetIndex != -1) listState.animateScrollToItem(targetIndex)
                        }
                    },
                    containerColor = RoutineTheme.colors.surface2,
                    contentColor = RoutineTheme.colors.primary,
                    shape = RoutineTheme.shapes.pill,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 20.dp)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MyLocation, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AHORA", style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }

            FloatingActionButton(
                onClick = { showQuickAdd = true },
                containerColor = RoutineTheme.colors.primary,
                contentColor = RoutineTheme.colors.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 16.dp)
                    .testTag("today_quick_add_fab")
            ) {
                Icon(Icons.Default.Add, "Añadir actividad")
            }
        }

        if (uiState.editingSpontaneousEntry != null) {
            val entry = uiState.editingSpontaneousEntry
            val editorRole = when (entry.root.instance.role) {
                DailyInstanceRole.TASK -> EditorRole.TASK
                DailyInstanceRole.REMINDER -> EditorRole.REMINDER
                DailyInstanceRole.ACTIVITY -> EditorRole.EVENT
            }
            SpontaneousEditorSheet(
                entry = entry,
                role = editorRole,
                onUpdateRole = { newRole ->
                    val domainRole = when (newRole) {
                        EditorRole.TASK -> DailyInstanceRole.TASK
                        EditorRole.REMINDER -> DailyInstanceRole.REMINDER
                        EditorRole.EVENT -> DailyInstanceRole.ACTIVITY
                    }
                    onUpdateInstanceRole(entry.root.instance.id, domainRole)
                },
                onUpdateTitle = onUpdateInstanceTitle,
                onUpdateSchedule = onUpdateInstanceSchedule,
                onUpdateDraftReminder = { abs, rel ->
                    onUpdateInstanceReminder(entry.root.instance.id, abs, rel)
                },
                onUpdateAlarm = { isAlarm, rel, abs ->
                    onUpdateInstanceAlarm(entry.root.instance.id, isAlarm, rel, abs)
                },
                onDelete = onDeleteInstance,
                onDismiss = onDismissSpontaneousEditor
            )
        }

        if (uiState.captureSchema != null && uiState.captureTargetId != null) {
            CaptureMetadataSheet(
                schema = uiState.captureSchema,
                targetTitle = uiState.captureTargetTitle,
                onCaptured = { json -> onMetadataCaptured(uiState.captureTargetId, json) },
                onDismiss = onCloseCapture
            )
        }

        if (uiState.pendingMove != null) {
            ConflictWarningDialog(
                pendingMove = uiState.pendingMove,
                onConfirm = onConfirmPendingMove,
                onDismiss = onCancelPendingMove,
                onChooseOther = {
                    val id = uiState.pendingMove.entry.root.instance.id
                    onCancelPendingMove()
                    if (uiState.pendingMove.entry.root.instance.isAdHoc) {
                        onEditSpontaneous(id)
                    } else {
                        moveTargetId = id
                    }
                }
            )
        }
    }
}

@Composable
private fun NotificationPermissionHealthBanner(
    needsNotificationPermission: Boolean,
    needsExactAlarmPermission: Boolean,
    onFixClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val title = if (needsNotificationPermission) {
        "Activa tus notificaciones"
    } else {
        "Habilita alarmas exactas"
    }
    val subtitle = if (needsNotificationPermission) {
        "Recibe avisos de rutinas, recordatorios y resúmenes diarios a tiempo."
    } else {
        "Permite alarmas exactas para evitar retrasos cuando el teléfono esté en reposo."
    }

    Surface(
        color = RoutineTheme.colors.warning.copy(alpha = 0.12f),
        shape = RoutineTheme.shapes.medium,
        border = BorderStroke(1.dp, RoutineTheme.colors.warning.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = RoutineTheme.colors.warning,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = RoutineTheme.typography.bodyBase.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = RoutineTheme.colors.onSurface
                )
                Text(
                    text = subtitle,
                    style = RoutineTheme.typography.bodySmall,
                    color = RoutineTheme.colors.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onFixClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text(
                    text = "Activar",
                    style = RoutineTheme.typography.codeSm.copy(fontWeight = FontWeight.Bold),
                    color = RoutineTheme.colors.warning
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cerrar aviso",
                    tint = RoutineTheme.colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
