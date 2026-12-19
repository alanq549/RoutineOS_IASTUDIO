package com.alan.routineos.core.notification

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.alan.routineos.core.alarm.AlarmRingingActivity
import com.alan.routineos.domain.model.DailyInstance
import com.alan.routineos.domain.model.DailyInstanceRole
import com.alan.routineos.domain.model.DailyInstanceStatus
import com.alan.routineos.feature.account.model.NotificationPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoutineAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefsRepository: NotificationPreferencesRepository? = null
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun hasNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun canScheduleExactAlarms(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    }

    fun canUseFullScreenIntent(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.canUseFullScreenIntent()
    }

    fun scheduleReminder(
        instanceId: String,
        title: String,
        triggerAtMillis: Long,
        advanceMinutes: Int? = null,
        roleType: String = "EVENTO",
        isAlarm: Boolean = false,
        timeWindow: String? = null,
        descriptionContext: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val effectiveAdvance = advanceMinutes?.takeIf { it > 0 } ?: 0
        val targetMillis = if (effectiveAdvance > 0) {
            triggerAtMillis - (effectiveAdvance * 60_000L)
        } else {
            triggerAtMillis
        }

        if (targetMillis <= nowMillis) return

        val requestCode = if (effectiveAdvance > 0) {
            advanceRequestCode(instanceId)
        } else {
            exactRequestCode(instanceId)
        }

        val msg = when {
            !descriptionContext.isNullOrBlank() && !descriptionContext.contains("Google Calendar", ignoreCase = true) ->
                descriptionContext
            effectiveAdvance > 0 && roleType == "CALENDAR" ->
                "Compromiso en $effectiveAdvance min · Google Calendar"
            effectiveAdvance > 0 ->
                "Comienza en $effectiveAdvance min · Tiempo de prepararte"
            roleType == "RECORDATORIO" -> "Recordatorio pendiente de hoy"
            roleType == "TAREA" -> "Tarea programada para este momento"
            else -> "Es hora de comenzar con esta rutina"
        }

        val intent = Intent(context, RoutineNotificationReceiver::class.java).apply {
            putExtra(RoutineNotificationReceiver.EXTRA_TITLE, title)
            putExtra(RoutineNotificationReceiver.EXTRA_MESSAGE, msg)
            putExtra(RoutineNotificationReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(RoutineNotificationReceiver.EXTRA_ROLE_TYPE, roleType)
            putExtra(RoutineNotificationReceiver.EXTRA_INSTANCE_ID, instanceId)
            putExtra(RoutineNotificationReceiver.EXTRA_IS_ALARM, isAlarm && effectiveAdvance == 0)
            putExtra(RoutineNotificationReceiver.EXTRA_TIME_WINDOW, timeWindow.orEmpty())
            putExtra(RoutineNotificationReceiver.EXTRA_ADVANCE_MINUTES, effectiveAdvance)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleAlarmInternal(
            triggerAtMillis = targetMillis,
            pendingIntent = pendingIntent,
            isAlarm = isAlarm && effectiveAdvance == 0,
            title = title,
            msg = msg,
            instanceId = instanceId,
            roleType = roleType,
            notificationId = requestCode
        )
    }

    fun cancelReminder(instanceId: String) {
        val codes = listOf(
            instanceId.hashCode(),
            advanceRequestCode(instanceId),
            exactRequestCode(instanceId)
        )
        codes.forEach { code ->
            val intent = Intent(context, RoutineNotificationReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    fun syncInstanceReminders(
        instances: List<DailyInstance>,
        date: LocalDate,
        prefs: NotificationPreferences = prefsRepository?.currentPreferencesSync() ?: NotificationPreferences(),
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val zone = ZoneId.systemDefault()
        instances.forEach { instance ->
            val plannedTriggers = NotificationSchedulePlanner.planRemindersForInstance(
                instance = instance,
                date = date,
                prefs = prefs,
                nowMillis = nowMillis,
                zoneId = zone
            )

            if (plannedTriggers.isEmpty()) {
                cancelReminder(instance.id)
                return@forEach
            }

            plannedTriggers.forEach { plan ->
                val triggerAtOriginalStart = if (plan.advanceMinutes > 0) {
                    plan.triggerAtMillis + (plan.advanceMinutes * 60_000L)
                } else {
                    plan.triggerAtMillis
                }
                scheduleReminder(
                    instanceId = instance.id,
                    title = instance.titleSnapshot,
                    triggerAtMillis = triggerAtOriginalStart,
                    advanceMinutes = plan.advanceMinutes.takeIf { it > 0 },
                    roleType = plan.roleType,
                    isAlarm = plan.isAlarm,
                    timeWindow = plan.timeWindow,
                    descriptionContext = plan.descriptionContext,
                    nowMillis = nowMillis
                )
            }
        }
    }

    fun scheduleDailyCheckIns(
        prefs: NotificationPreferences = prefsRepository?.currentPreferencesSync() ?: NotificationPreferences(),
        now: LocalDateTime = LocalDateTime.now()
    ) {
        scheduleOrCancelCheckIn(
            slot = CheckInSlot.MORNING,
            enabled = prefs.morningBriefing,
            now = now
        )
        scheduleOrCancelCheckIn(
            slot = CheckInSlot.MIDDAY,
            enabled = prefs.middayCheckIn,
            now = now
        )
        scheduleOrCancelCheckIn(
            slot = CheckInSlot.EVENING,
            enabled = prefs.eveningReview,
            now = now
        )
    }

    fun scheduleNextOccurrenceForCheckIn(typeKey: String, now: LocalDateTime = LocalDateTime.now()) {
        val slot = CheckInSlot.entries.find { it.key == typeKey } ?: return
        val prefs = prefsRepository?.currentPreferencesSync() ?: NotificationPreferences()
        val enabled = when (slot) {
            CheckInSlot.MORNING -> prefs.morningBriefing
            CheckInSlot.MIDDAY -> prefs.middayCheckIn
            CheckInSlot.EVENING -> prefs.eveningReview
        }
        if (enabled) {
            scheduleOrCancelCheckIn(slot, enabled = true, now = now.plusMinutes(1))
        }
    }

    fun sendTestNotificationNow() {
        val testIntent = Intent(context, RoutineNotificationReceiver::class.java).apply {
            action = RoutineNotificationReceiver.ACTION_TEST_NOTIFICATION
            putExtra(RoutineNotificationReceiver.EXTRA_NOTIFICATION_ID, TEST_NOTIFICATION_ID)
            putExtra(RoutineNotificationReceiver.EXTRA_TITLE, "Prueba de RoutineOS")
            putExtra(RoutineNotificationReceiver.EXTRA_MESSAGE, "Las notificaciones y alarmas están funcionando correctamente")
            putExtra(RoutineNotificationReceiver.EXTRA_ROLE_TYPE, "RUTINA")
            putExtra(RoutineNotificationReceiver.EXTRA_TIME_WINDOW, "Ahora")
            putExtra(RoutineNotificationReceiver.EXTRA_IS_ALARM, false)
        }
        context.sendBroadcast(testIntent)
    }

    private fun scheduleOrCancelCheckIn(
        slot: CheckInSlot,
        enabled: Boolean,
        now: LocalDateTime
    ) {
        val intent = Intent(context, RoutineNotificationReceiver::class.java).apply {
            action = RoutineNotificationReceiver.ACTION_DAILY_CHECKIN
            putExtra(RoutineNotificationReceiver.EXTRA_CHECKIN_TYPE, slot.key)
            putExtra(RoutineNotificationReceiver.EXTRA_NOTIFICATION_ID, slot.requestCode)
        }

        if (!enabled) {
            val existing = PendingIntent.getBroadcast(
                context,
                slot.requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (existing != null) {
                alarmManager.cancel(existing)
                existing.cancel()
            }
            return
        }

        val triggerMillis = NotificationSchedulePlanner.computeNextCheckInTriggerMillis(
            hour = slot.hour,
            minute = slot.minute,
            now = now,
            zoneId = ZoneId.systemDefault()
        )

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            slot.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactOrIdle(triggerMillis, pendingIntent)
    }

    private fun scheduleAlarmInternal(
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
        isAlarm: Boolean,
        title: String,
        msg: String,
        instanceId: String,
        roleType: String,
        notificationId: Int
    ) {
        try {
            if (isAlarm && canScheduleExactAlarms()) {
                val showIntent = Intent(context, AlarmRingingActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(AlarmRingingActivity.EXTRA_TITLE, title)
                    putExtra(AlarmRingingActivity.EXTRA_SUBTITLE, msg)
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

                val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showPendingIntent)
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            } else {
                scheduleExactOrIdle(triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun scheduleExactOrIdle(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    enum class CheckInSlot(val key: String, val hour: Int, val minute: Int, val requestCode: Int) {
        MORNING("MORNING", 8, 30, 91001),
        MIDDAY("MIDDAY", 14, 0, 91002),
        EVENING("EVENING", 21, 0, 91003)
    }

    private fun advanceRequestCode(instanceId: String): Int = NotificationSchedulePlanner.advanceRequestCode(instanceId)
    private fun exactRequestCode(instanceId: String): Int = NotificationSchedulePlanner.exactRequestCode(instanceId)

    companion object {
        private const val TEST_NOTIFICATION_ID = 99001
    }
}
