package com.alan.routineos.core.notification

import com.alan.routineos.domain.model.DailyInstance
import com.alan.routineos.domain.model.DailyInstanceRole
import com.alan.routineos.domain.model.DailyInstanceStatus
import com.alan.routineos.feature.account.model.NotificationPreferences
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class PlannedReminderTrigger(
    val requestCode: Int,
    val triggerAtMillis: Long,
    val advanceMinutes: Int,
    val roleType: String,
    val isAlarm: Boolean,
    val timeWindow: String,
    val descriptionContext: String?
)

object NotificationSchedulePlanner {

    fun advanceRequestCode(instanceId: String): Int = instanceId.hashCode() * 31 + 1

    fun exactRequestCode(instanceId: String): Int = instanceId.hashCode() * 31 + 2

    fun computeNextCheckInTriggerMillis(
        hour: Int,
        minute: Int,
        now: LocalDateTime,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val todayTarget = now.toLocalDate().atTime(hour, minute)
        val targetDateTime = if (todayTarget.isAfter(now)) todayTarget else todayTarget.plusDays(1)
        return targetDateTime.atZone(zoneId).toInstant().toEpochMilli()
    }

    fun planRemindersForInstance(
        instance: DailyInstance,
        date: LocalDate,
        prefs: NotificationPreferences,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<PlannedReminderTrigger> {
        if (instance.status == DailyInstanceStatus.COMPLETED ||
            instance.status == DailyInstanceStatus.OMITTED
        ) {
            return emptyList()
        }

        val startMinutes = instance.plannedStartTime
        val endMinutes = instance.plannedEndTime ?: instance.plannedDurationMinutes?.let { dur ->
            startMinutes?.plus(dur)
        }
        val reminderAbs = instance.reminderAbs
        val reminderRel = instance.reminderRel

        if (reminderRel == -1 && reminderAbs == null) {
            return emptyList()
        }

        val wantsAlarm = (instance.isAlarm || instance.role == DailyInstanceRole.REMINDER) && prefs.reminderAlarms

        val roleType = when {
            instance.descriptionSnapshot.contains("Google Calendar", ignoreCase = true) -> "CALENDAR"
            instance.role == DailyInstanceRole.REMINDER -> "RECORDATORIO"
            instance.role == DailyInstanceRole.TASK -> "TAREA"
            else -> "RUTINA"
        }

        val timeWindow = when {
            startMinutes != null && endMinutes != null && endMinutes > startMinutes ->
                "${formatMinutes(startMinutes)} - ${formatMinutes(endMinutes)}"
            startMinutes != null -> formatMinutes(startMinutes)
            reminderAbs != null -> formatMinutes(reminderAbs)
            else -> ""
        }

        val desc = instance.descriptionSnapshot.takeIf { it.isNotBlank() }
        val triggers = mutableListOf<PlannedReminderTrigger>()

        if (reminderAbs != null) {
            val trigger = date.atStartOfDay(zoneId)
                .plusMinutes(reminderAbs.toLong())
                .toInstant()
                .toEpochMilli()
            if (trigger > nowMillis) {
                triggers.add(
                    PlannedReminderTrigger(
                        requestCode = exactRequestCode(instance.id),
                        triggerAtMillis = trigger,
                        advanceMinutes = 0,
                        roleType = roleType,
                        isAlarm = wantsAlarm,
                        timeWindow = timeWindow,
                        descriptionContext = desc
                    )
                )
            }
        }

        if (startMinutes != null) {
            val exactTrigger = date.atStartOfDay(zoneId)
                .plusMinutes(startMinutes.toLong())
                .toInstant()
                .toEpochMilli()

            val advanceMinutes = when {
                reminderRel != null && reminderRel > 0 -> reminderRel
                prefs.routineAdvanceNotice -> prefs.advanceNoticeMinutes.coerceAtLeast(1)
                else -> 0
            }

            if (advanceMinutes > 0) {
                val advanceTrigger = exactTrigger - (advanceMinutes * 60_000L)
                if (advanceTrigger > nowMillis) {
                    triggers.add(
                        PlannedReminderTrigger(
                            requestCode = advanceRequestCode(instance.id),
                            triggerAtMillis = advanceTrigger,
                            advanceMinutes = advanceMinutes,
                            roleType = roleType,
                            isAlarm = false,
                            timeWindow = timeWindow,
                            descriptionContext = desc
                        )
                    )
                }
            }

            val advanceAlreadyPassed = advanceMinutes > 0 && (exactTrigger - advanceMinutes * 60_000L) <= nowMillis
            val shouldScheduleExact = wantsAlarm || prefs.exactStartAlert || advanceAlreadyPassed
            if (shouldScheduleExact && reminderAbs == null && exactTrigger > nowMillis) {
                triggers.add(
                    PlannedReminderTrigger(
                        requestCode = exactRequestCode(instance.id),
                        triggerAtMillis = exactTrigger,
                        advanceMinutes = 0,
                        roleType = roleType,
                        isAlarm = wantsAlarm,
                        timeWindow = timeWindow,
                        descriptionContext = desc
                    )
                )
            }
        }

        return triggers
    }

    fun formatMinutes(minutes: Int): String {
        val h = (minutes / 60) % 24
        val m = minutes % 60
        return "%02d:%02d".format(h, m)
    }
}
