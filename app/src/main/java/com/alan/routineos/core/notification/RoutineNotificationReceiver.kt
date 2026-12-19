package com.alan.routineos.core.notification

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.alan.routineos.MainActivity
import com.alan.routineos.R
import com.alan.routineos.core.alarm.AlarmAudioPlayer
import com.alan.routineos.core.alarm.AlarmRingingActivity
import com.alan.routineos.domain.model.DailyInstanceStatus
import com.alan.routineos.domain.model.HierarchicalTimelineEntry
import com.alan.routineos.domain.model.ScheduleTarget
import com.alan.routineos.domain.repository.ActivityRepository
import com.alan.routineos.domain.usecase.GetHierarchicalTimelineUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class RoutineNotificationReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: ActivityRepository

    @Inject
    lateinit var syncCoordinator: RoutineNotificationSyncCoordinator

    @Inject
    lateinit var getHierarchicalTimelineUseCase: GetHierarchicalTimelineUseCase

    @Inject
    lateinit var alarmScheduler: RoutineAlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        ) {
            createNotificationChannels(context)
            if (::syncCoordinator.isInitialized) {
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        syncCoordinator.syncUpcoming()
                    } catch (_: Exception) {
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            return
        }

        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 1001)

        // Action: Stop Alarm
        if (action == ACTION_STOP_ALARM) {
            AlarmAudioPlayer.stop()
            NotificationManagerCompat.from(context).cancel(notificationId)
            return
        }

        // Action: Proactive Daily Check-In (Morning, Midday, Evening)
        if (action == ACTION_DAILY_CHECKIN) {
            createNotificationChannels(context)
            val checkInType = intent.getStringExtra(EXTRA_CHECKIN_TYPE) ?: "MORNING"
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    postContextualCheckInNotification(context, checkInType, notificationId)
                    if (::alarmScheduler.isInitialized) {
                        alarmScheduler.scheduleNextOccurrenceForCheckIn(checkInType)
                    }
                } catch (_: Exception) {
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        val title = intent.getStringExtra(EXTRA_TITLE) ?: "RoutineOS"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "Tienes una actividad programada"
        val roleType = intent.getStringExtra(EXTRA_ROLE_TYPE) ?: "RUTINA"
        val instanceId = intent.getStringExtra(EXTRA_INSTANCE_ID) ?: ""
        val isAlarm = intent.getBooleanExtra(EXTRA_IS_ALARM, false)
        val timeWindow = intent.getStringExtra(EXTRA_TIME_WINDOW).orEmpty()
        val advanceMinutes = intent.getIntExtra(EXTRA_ADVANCE_MINUTES, 0)

        // Action: Complete directly from tray / lockscreen notification
        if (action == ACTION_COMPLETE_FROM_NOTIFICATION) {
            AlarmAudioPlayer.stop()
            NotificationManagerCompat.from(context).cancel(notificationId)
            if (instanceId.isBlank() || !::repository.isInitialized) return
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val todayEpoch = LocalDate.now().toEpochDay()
                    val instances = repository.getDailyInstancesForDate(todayEpoch).firstOrNull().orEmpty()
                    val match = instances.find { it.id == instanceId }
                    if (match != null) {
                        val target = match.target
                        val hasOperationalSchema = when (target) {
                            is ScheduleTarget.Node -> repository.getMetadataSchema(target.id, "NODE")
                                .firstOrNull()?.fields?.any { !it.isReadOnly } == true
                            is ScheduleTarget.Definition -> repository.getMetadataSchema(target.id, "DEFINITION")
                                .firstOrNull()?.fields?.any { !it.isReadOnly } == true
                            null -> false
                        }
                        if (hasOperationalSchema) {
                            val openIntent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                            try {
                                context.startActivity(openIntent)
                            } catch (_: Exception) {
                            }
                        } else {
                            repository.upsertDailyInstance(match.copy(status = DailyInstanceStatus.COMPLETED))
                            repository.registerInstanceExecution(match, "{}")
                            if (::syncCoordinator.isInitialized) {
                                syncCoordinator.syncUpcoming()
                            }
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        // Action: Snooze 5 Minutes
        if (action == ACTION_SNOOZE_5_MIN) {
            AlarmAudioPlayer.stop()
            NotificationManagerCompat.from(context).cancel(notificationId)
            scheduleSnooze5Min(
                context = context,
                title = title,
                message = if (isAlarm) "Alarma pospuesta · Sonará en 5 minutos" else "Recordatorio pospuesto · Comienza en 5 minutos",
                instanceId = instanceId,
                notificationId = notificationId,
                roleType = roleType,
                isAlarm = isAlarm,
                timeWindow = timeWindow
            )
            return
        }

        createNotificationChannels(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, RoutineNotificationReceiver::class.java).apply {
            this.action = ACTION_SNOOZE_5_MIN
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_MESSAGE, message)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_ROLE_TYPE, roleType)
            putExtra(EXTRA_INSTANCE_ID, instanceId)
            putExtra(EXTRA_IS_ALARM, isAlarm)
            putExtra(EXTRA_TIME_WINDOW, timeWindow)
            putExtra(EXTRA_ADVANCE_MINUTES, 5)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 5000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // ==========================================
        // CASE A: POLITE NOTIFICATION IN TRAY / LOCKSCREEN (STITCH CARD)
        // ==========================================
        if (!isAlarm) {
            val completeIntent = Intent(context, RoutineNotificationReceiver::class.java).apply {
                this.action = ACTION_COMPLETE_FROM_NOTIFICATION
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_INSTANCE_ID, instanceId)
                putExtra(EXTRA_ROLE_TYPE, roleType)
                putExtra(EXTRA_TITLE, title)
            }
            val completePendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId + 7000,
                completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val primaryActionIntent = when (roleType) {
                "TAREA", "RECORDATORIO" -> if (instanceId.isNotBlank()) completePendingIntent else contentPendingIntent
                else -> contentPendingIntent
            }

            val styleConfig = resolveNotificationStyle(roleType = roleType, isAlarm = false)
            val compactView = buildCompactRemoteViews(
                context = context,
                style = styleConfig,
                title = title,
                message = message,
                timeWindow = timeWindow,
                advanceMinutes = advanceMinutes
            )
            val expandedView = buildExpandedRemoteViews(
                context = context,
                style = styleConfig,
                title = title,
                message = message,
                timeWindow = timeWindow,
                advanceMinutes = advanceMinutes,
                primaryIntent = primaryActionIntent,
                secondaryIntent = snoozePendingIntent,
                openIntent = contentPendingIntent
            )

            val notification = NotificationCompat.Builder(context, REMINDERS_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_routine)
                .setColor(styleConfig.accentColor)
                .setContentTitle(title)
                .setContentText(message)
                .setSubText(styleConfig.subText)
                .setCustomContentView(compactView)
                .setCustomBigContentView(expandedView)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(contentPendingIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(notificationId, notification)
            } catch (_: SecurityException) {
            }
            return
        }

        // ==========================================
        // CASE B: REAL ALARM (FULL SCREEN OVER LOCK SCREEN + STITCH CARD + CONTINUOUS AUDIO)
        // ==========================================
        try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            @Suppress("DEPRECATION")
            val wakeLock = powerManager.newWakeLock(
                PowerManager.FULL_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "RoutineOS:AlarmWakeLock"
            )
            wakeLock.acquire(30000L)
        } catch (_: Exception) {
        }

        AlarmAudioPlayer.start(context)

        val alarmIntent = Intent(context, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmRingingActivity.EXTRA_TITLE, title)
            putExtra(AlarmRingingActivity.EXTRA_SUBTITLE, message)
            putExtra(AlarmRingingActivity.EXTRA_INSTANCE_ID, instanceId)
            putExtra(AlarmRingingActivity.EXTRA_ROLE_TYPE, roleType)
            putExtra(AlarmRingingActivity.EXTRA_NOTIFICATION_ID, notificationId)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            context.startActivity(alarmIntent)
        } catch (_: Exception) {
        }

        val stopIntent = Intent(context, RoutineNotificationReceiver::class.java).apply {
            this.action = ACTION_STOP_ALARM
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 3000,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmStyle = resolveNotificationStyle(roleType = roleType, isAlarm = true)
        val alarmCompact = buildCompactRemoteViews(
            context = context,
            style = alarmStyle,
            title = title,
            message = message,
            timeWindow = timeWindow,
            advanceMinutes = advanceMinutes
        )
        val alarmExpanded = buildExpandedRemoteViews(
            context = context,
            style = alarmStyle,
            title = title,
            message = message,
            timeWindow = timeWindow,
            advanceMinutes = advanceMinutes,
            primaryIntent = stopPendingIntent,
            secondaryIntent = snoozePendingIntent,
            openIntent = fullScreenPendingIntent
        )

        val alarmNotification = NotificationCompat.Builder(context, ALARMS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_routine)
            .setColor(alarmStyle.accentColor)
            .setContentTitle("ALARMA // $title")
            .setContentText(message)
            .setSubText("RoutineOS Alarma")
            .setCustomContentView(alarmCompact)
            .setCustomBigContentView(alarmExpanded)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, alarmNotification)
        } catch (_: SecurityException) {
        }
    }

    private suspend fun postContextualCheckInNotification(
        context: Context,
        checkInType: String,
        notificationId: Int
    ) {
        val entries = if (::getHierarchicalTimelineUseCase.isInitialized) {
            getHierarchicalTimelineUseCase(LocalDate.now()).firstOrNull().orEmpty()
        } else {
            emptyList()
        }

        val leaves = collectLeaves(entries)
        val total = leaves.size
        val completed = leaves.count { it.root.instance.status == DailyInstanceStatus.COMPLETED }
        val pendingLeaves = leaves
            .filter {
                it.root.instance.status != DailyInstanceStatus.COMPLETED &&
                    it.root.instance.status != DailyInstanceStatus.OMITTED
            }
            .sortedBy { it.effectiveStartTimeMinutes ?: Int.MAX_VALUE }
        val pendingCount = pendingLeaves.size
        val nextPending = pendingLeaves.firstOrNull()
        val nextTitle = nextPending?.root?.instance?.titleSnapshot
        val nextTime = nextPending?.effectiveStartTimeMinutes?.let { "%02d:%02d".format(it / 60, it % 60) }

        val (title, message, pillLabel, slotWindow) = when (checkInType) {
            "MIDDAY" -> CheckInCopy(
                title = when {
                    total == 0 -> "Check-in de mediodía"
                    pendingCount == 0 -> "¡Vas al 100% ($completed/$total)!"
                    else -> "Check-in: $completed de $total listas"
                },
                message = when {
                    total == 0 -> "¿Cómo va tu tarde? Registra un bloque o tarea rápida en tu día."
                    pendingCount == 0 -> "Excelente ritmo. Tómate un respiro o añade un objetivo extra."
                    else -> "Sigue con ${nextTitle ?: "tu siguiente pendiente"}. Abre RoutineOS para avanzar."
                },
                pillLabel = "CHECK-IN // 14:00",
                slotWindow = "14:00 · Mediodía"
            )
            "EVENING" -> CheckInCopy(
                title = when {
                    total == 0 -> "Cierre del día"
                    pendingCount == 0 -> "¡Día completado ($total/$total)!"
                    else -> "Resumen del día · $completed/$total"
                },
                message = when {
                    total == 0 -> "Prepara 1 hábito o meta para arrancar mañana con claridad."
                    pendingCount == 0 -> "Jornada cerrada al 100%. Revisa tus métricas o planea mañana."
                    else -> "Quedan $pendingCount actividades pendientes antes de cerrar tu jornada."
                },
                pillLabel = "CIERRE // 21:00",
                slotWindow = "21:00 · Noche"
            )
            else -> CheckInCopy(
                title = if (total == 0) "Tu día está despejado" else "Plan de hoy · $total actividades",
                message = when {
                    total == 0 -> "Agrega 1 bloque o tarea clave hoy para mantener tu impulso."
                    nextTitle != null -> "Próximo: $nextTitle${nextTime?.let { " ($it)" } ?: ""}. ¡Comienza con foco!"
                    else -> "Tienes $pendingCount actividades listas para revisar hoy."
                },
                pillLabel = "RESUMEN // 08:30",
                slotWindow = "08:30 · Mañana"
            )
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, RoutineNotificationReceiver::class.java).apply {
            action = ACTION_SNOOZE_5_MIN
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_MESSAGE, message)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_ROLE_TYPE, "RUTINA")
            putExtra(EXTRA_INSTANCE_ID, "")
            putExtra(EXTRA_IS_ALARM, false)
            putExtra(EXTRA_TIME_WINDOW, slotWindow)
            putExtra(EXTRA_ADVANCE_MINUTES, 5)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 5000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val styleConfig = resolveNotificationStyle(roleType = "RUTINA", isAlarm = false).copy(
            pillText = pillLabel,
            subText = "Check-in RoutineOS",
            primaryBtnText = "▶ VER MI DÍA"
        )

        val compactView = buildCompactRemoteViews(
            context = context,
            style = styleConfig,
            title = title,
            message = message,
            timeWindow = slotWindow,
            advanceMinutes = 0
        )
        val expandedView = buildExpandedRemoteViews(
            context = context,
            style = styleConfig,
            title = title,
            message = message,
            timeWindow = slotWindow,
            advanceMinutes = 0,
            primaryIntent = contentPendingIntent,
            secondaryIntent = snoozePendingIntent,
            openIntent = contentPendingIntent
        )

        val notification = NotificationCompat.Builder(context, REMINDERS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_routine)
            .setColor(styleConfig.accentColor)
            .setContentTitle(title)
            .setContentText(message)
            .setSubText("Check-in diario")
            .setCustomContentView(compactView)
            .setCustomBigContentView(expandedView)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun collectLeaves(entries: List<HierarchicalTimelineEntry>): List<HierarchicalTimelineEntry> {
        val result = mutableListOf<HierarchicalTimelineEntry>()
        fun collect(items: List<HierarchicalTimelineEntry>) {
            items.forEach { item ->
                if (item.children.isEmpty()) {
                    result.add(item)
                } else {
                    collect(item.children)
                }
            }
        }
        collect(entries)
        return result
    }

    private data class CheckInCopy(
        val title: String,
        val message: String,
        val pillLabel: String,
        val slotWindow: String
    )

    private data class NotificationVisualStyle(
        val accentColor: Int,
        val subText: String,
        val pillText: String,
        val codeChipText: String,
        val primaryBtnText: String,
        val primaryBtnTextColor: Int,
        val openLinkText: String,
        val cardBgRes: Int,
        val barBgRes: Int,
        val pillBgRes: Int,
        val circleBgRes: Int,
        val iconRes: Int,
        val primaryBtnBgRes: Int
    )

    private fun resolveNotificationStyle(roleType: String, isAlarm: Boolean): NotificationVisualStyle {
        return when (roleType) {
            "TAREA" -> NotificationVisualStyle(
                accentColor = 0xFF818CF8.toInt(),
                subText = "Tarea puntual",
                pillText = if (isAlarm) "ALARMA // TAREA" else "TAREA PUNTUAL",
                codeChipText = "[TAREA]",
                primaryBtnText = if (isAlarm) "■ DETENER" else "✓ COMPLETAR",
                primaryBtnTextColor = if (isAlarm) 0xFF090D12.toInt() else 0xFF5AF0B3.toInt(),
                openLinkText = "VER DETALLE ›",
                cardBgRes = R.drawable.bg_notif_card_task,
                barBgRes = R.drawable.bg_notif_bar_task,
                pillBgRes = R.drawable.bg_notif_pill_task,
                circleBgRes = R.drawable.bg_notif_circle_task,
                iconRes = R.drawable.ic_notif_task_terminal,
                primaryBtnBgRes = if (isAlarm) R.drawable.bg_notif_btn_primary_emerald else R.drawable.bg_notif_btn_secondary
            )
            "RECORDATORIO" -> NotificationVisualStyle(
                accentColor = 0xFFFBBF24.toInt(),
                subText = "Recordatorio",
                pillText = if (isAlarm) "ALARMA // AVISO" else "RECORDATORIO",
                codeChipText = "[AVISO]",
                primaryBtnText = if (isAlarm) "■ DETENER" else "✓ LISTO",
                primaryBtnTextColor = 0xFFFBBF24.toInt(),
                openLinkText = "ABRIR ›",
                cardBgRes = R.drawable.bg_notif_card_reminder,
                barBgRes = R.drawable.bg_notif_bar_reminder,
                pillBgRes = R.drawable.bg_notif_pill_reminder,
                circleBgRes = R.drawable.bg_notif_circle_reminder,
                iconRes = R.drawable.ic_notif_reminder_bell,
                primaryBtnBgRes = R.drawable.bg_notif_btn_primary_amber
            )
            "CALENDAR" -> NotificationVisualStyle(
                accentColor = 0xFFC0C1FF.toInt(),
                subText = "Google Calendar",
                pillText = if (isAlarm) "ALARMA // CALENDAR" else "GOOGLE CALENDAR",
                codeChipText = "[CAL]",
                primaryBtnText = if (isAlarm) "■ DETENER" else "▶ ABRIR EVENTO",
                primaryBtnTextColor = 0xFF090D12.toInt(),
                openLinkText = "VER HOY ›",
                cardBgRes = R.drawable.bg_notif_card_calendar,
                barBgRes = R.drawable.bg_notif_bar_calendar,
                pillBgRes = R.drawable.bg_notif_pill_calendar,
                circleBgRes = R.drawable.bg_notif_circle_calendar,
                iconRes = R.drawable.ic_notif_clock,
                primaryBtnBgRes = R.drawable.bg_notif_btn_primary_emerald
            )
            else -> NotificationVisualStyle(
                accentColor = 0xFF5AF0B3.toInt(),
                subText = "Rutina",
                pillText = if (isAlarm) "ALARMA // BLOQUE" else "RUTINA // PROGRAMADA",
                codeChipText = "[RUTINA]",
                primaryBtnText = if (isAlarm) "■ DETENER" else "▶ INICIAR AHORA",
                primaryBtnTextColor = 0xFF090D12.toInt(),
                openLinkText = "VER PASOS ›",
                cardBgRes = R.drawable.bg_notif_card_routine,
                barBgRes = R.drawable.bg_notif_bar_routine,
                pillBgRes = R.drawable.bg_notif_pill_routine,
                circleBgRes = R.drawable.bg_notif_circle_routine,
                iconRes = R.drawable.ic_notification_routine,
                primaryBtnBgRes = R.drawable.bg_notif_btn_primary_emerald
            )
        }
    }

    private fun buildCompactRemoteViews(
        context: Context,
        style: NotificationVisualStyle,
        title: String,
        message: String,
        timeWindow: String,
        advanceMinutes: Int
    ): RemoteViews {
        val timeBadge = when {
            advanceMinutes > 0 -> "En $advanceMinutes min"
            timeWindow.isNotBlank() -> timeWindow
            else -> "Ahora"
        }
        return RemoteViews(context.packageName, R.layout.notification_routine_compact).apply {
            setInt(R.id.notif_card_root, "setBackgroundResource", style.cardBgRes)
            setInt(R.id.notif_accent_bar, "setBackgroundResource", style.barBgRes)
            setInt(R.id.notif_icon_bg, "setBackgroundResource", style.circleBgRes)
            setImageViewResource(R.id.notif_icon, style.iconRes)
            setInt(R.id.notif_icon, "setColorFilter", style.accentColor)
            setTextColor(R.id.notif_brand, style.accentColor)
            setInt(R.id.notif_badge, "setBackgroundResource", style.pillBgRes)
            setTextViewText(R.id.notif_badge, style.pillText)
            setTextColor(R.id.notif_badge, style.accentColor)
            setTextViewText(R.id.notif_time, timeBadge)
            setTextViewText(R.id.notif_title, title)
            setTextViewText(R.id.notif_message, message)
        }
    }

    private fun buildExpandedRemoteViews(
        context: Context,
        style: NotificationVisualStyle,
        title: String,
        message: String,
        timeWindow: String,
        advanceMinutes: Int,
        primaryIntent: PendingIntent,
        secondaryIntent: PendingIntent,
        openIntent: PendingIntent
    ): RemoteViews {
        val timeBadge = when {
            advanceMinutes > 0 -> "En $advanceMinutes min"
            timeWindow.isNotBlank() -> timeWindow
            else -> "Ahora"
        }
        val windowLabel = timeWindow.ifBlank { "Horario activo" }
        val countdownLabel = when {
            advanceMinutes > 0 -> "Inicia en $advanceMinutes min"
            else -> style.subText
        }

        return RemoteViews(context.packageName, R.layout.notification_routine_expanded).apply {
            setInt(R.id.notif_card_root, "setBackgroundResource", style.cardBgRes)
            setInt(R.id.notif_accent_bar, "setBackgroundResource", style.barBgRes)
            setInt(R.id.notif_icon_bg, "setBackgroundResource", style.circleBgRes)
            setImageViewResource(R.id.notif_icon, style.iconRes)
            setInt(R.id.notif_icon, "setColorFilter", style.accentColor)
            setTextColor(R.id.notif_brand, style.accentColor)
            setInt(R.id.notif_badge, "setBackgroundResource", style.pillBgRes)
            setTextViewText(R.id.notif_badge, style.pillText)
            setTextColor(R.id.notif_badge, style.accentColor)
            setTextViewText(R.id.notif_time, timeBadge)
            setTextViewText(R.id.notif_title, title)
            setTextViewText(R.id.notif_code_chip, style.codeChipText)
            setTextViewText(R.id.notif_message, message)

            setInt(R.id.notif_clock_icon, "setColorFilter", style.accentColor)
            setTextViewText(R.id.notif_time_window, windowLabel)
            setTextColor(R.id.notif_time_window, style.accentColor)
            setTextViewText(R.id.notif_countdown, countdownLabel)

            setInt(R.id.notif_btn_primary, "setBackgroundResource", style.primaryBtnBgRes)
            setTextViewText(R.id.notif_btn_primary, style.primaryBtnText)
            setTextColor(R.id.notif_btn_primary, style.primaryBtnTextColor)
            setOnClickPendingIntent(R.id.notif_btn_primary, primaryIntent)

            setTextViewText(R.id.notif_btn_secondary, "+5 MIN")
            setOnClickPendingIntent(R.id.notif_btn_secondary, secondaryIntent)

            setTextViewText(R.id.notif_btn_open, style.openLinkText)
            setOnClickPendingIntent(R.id.notif_btn_open, openIntent)
        }
    }

    private fun scheduleSnooze5Min(
        context: Context,
        title: String,
        message: String,
        instanceId: String,
        notificationId: Int,
        roleType: String,
        isAlarm: Boolean,
        timeWindow: String
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + (5 * 60 * 1000L)

        val intent = Intent(context, RoutineNotificationReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_MESSAGE, message)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_ROLE_TYPE, roleType)
            putExtra(EXTRA_INSTANCE_ID, instanceId)
            putExtra(EXTRA_IS_ALARM, isAlarm)
            putExtra(EXTRA_TIME_WINDOW, timeWindow)
            putExtra(EXTRA_ADVANCE_MINUTES, 5)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

        if (isAlarm && canExact) {
            val showIntent = Intent(context, AlarmRingingActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AlarmRingingActivity.EXTRA_TITLE, title)
                putExtra(AlarmRingingActivity.EXTRA_SUBTITLE, message)
                putExtra(AlarmRingingActivity.EXTRA_INSTANCE_ID, instanceId)
                putExtra(AlarmRingingActivity.EXTRA_ROLE_TYPE, roleType)
                putExtra(AlarmRingingActivity.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val showPendingIntent = PendingIntent.getActivity(
                context,
                notificationId + 1000,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAt, showPendingIntent),
                    pendingIntent
                )
                return
            } catch (_: SecurityException) {
            }
        }

        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    private fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val remindersChannel = NotificationChannel(
                REMINDERS_CHANNEL_ID,
                "Avisos y Notificaciones de Rutinas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones en bandeja para eventos y check-ins diarios"
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(remindersChannel)

            val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val alarmsChannel = NotificationChannel(
                ALARMS_CHANNEL_ID,
                "Alarmas de Rutinas y Recordatorios",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alarmas a todo volumen que despiertan el teléfono para eventos y recordatorios"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 1000, 600, 1000, 600)
                setSound(alarmSound, audioAttributes)
                setBypassDnd(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(alarmsChannel)
        }
    }

    companion object {
        const val REMINDERS_CHANNEL_ID = "routine_reminders_channel"
        const val ALARMS_CHANNEL_ID = "routine_alarms_channel"
        const val ACTION_STOP_ALARM = "com.alan.routineos.ACTION_STOP_ALARM"
        const val ACTION_SNOOZE_5_MIN = "com.alan.routineos.ACTION_SNOOZE_5_MIN"
        const val ACTION_COMPLETE_FROM_NOTIFICATION = "com.alan.routineos.ACTION_COMPLETE_FROM_NOTIFICATION"
        const val ACTION_DAILY_CHECKIN = "com.alan.routineos.ACTION_DAILY_CHECKIN"
        const val ACTION_TEST_NOTIFICATION = "com.alan.routineos.ACTION_TEST_NOTIFICATION"
        const val EXTRA_TITLE = "extra_notification_title"
        const val EXTRA_MESSAGE = "extra_notification_message"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_ROLE_TYPE = "extra_notification_role_type"
        const val EXTRA_INSTANCE_ID = "extra_notification_instance_id"
        const val EXTRA_IS_ALARM = "extra_is_alarm"
        const val EXTRA_TIME_WINDOW = "extra_notification_time_window"
        const val EXTRA_ADVANCE_MINUTES = "extra_notification_advance_minutes"
        const val EXTRA_CHECKIN_TYPE = "extra_checkin_type"
    }
}
