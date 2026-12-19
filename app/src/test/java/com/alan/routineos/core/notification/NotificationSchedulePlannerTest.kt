package com.alan.routineos.core.notification

import com.alan.routineos.domain.model.DailyInstance
import com.alan.routineos.domain.model.DailyInstanceRole
import com.alan.routineos.domain.model.DailyInstanceStatus
import com.alan.routineos.feature.account.model.NotificationPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class NotificationSchedulePlannerTest {

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 9)

    private fun millisAt(hour: Int, minute: Int, date: LocalDate = today): Long {
        return date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    }

    @Test
    fun `schedules both distinct advance and exact-start notifications when advance window is in future`() {
        val instance = DailyInstance(
            id = "gym_block",
            target = null,
            scheduledDate = today.toEpochDay(),
            titleSnapshot = "Entrenamiento",
            descriptionSnapshot = "Bloque de fuerza",
            plannedStartTime = 10 * 60, // 10:00
            plannedEndTime = 11 * 60,
            status = DailyInstanceStatus.PLANNED,
            role = DailyInstanceRole.ACTIVITY
        )

        val prefs = NotificationPreferences(
            exactStartAlert = true,
            routineAdvanceNotice = true,
            advanceNoticeMinutes = 15
        )

        val now = millisAt(9, 0)
        val slots = NotificationSchedulePlanner.planRemindersForInstance(instance, today, prefs, now, zone)

        assertEquals(2, slots.size)
        assertNotEquals(slots[0].requestCode, slots[1].requestCode)
        assertEquals(millisAt(9, 45), slots[0].triggerAtMillis)
        assertEquals(15, slots[0].advanceMinutes)
        assertEquals(millisAt(10, 0), slots[1].triggerAtMillis)
        assertEquals(0, slots[1].advanceMinutes)
    }

    @Test
    fun `falls back to exact-start alert when advance notice window already passed`() {
        val instance = DailyInstance(
            id = "standup_task",
            target = null,
            scheduledDate = today.toEpochDay(),
            titleSnapshot = "Daily Standup",
            descriptionSnapshot = "",
            plannedStartTime = 10 * 60, // 10:00
            status = DailyInstanceStatus.PLANNED,
            role = DailyInstanceRole.TASK
        )

        val prefs = NotificationPreferences(
            exactStartAlert = false, // even if user only wanted advance, fallback ensures start alert fires!
            routineAdvanceNotice = true,
            advanceNoticeMinutes = 15
        )

        // Current time is 09:52 — 8 minutes before start, so 15-min advance already passed
        val now = millisAt(9, 52)
        val slots = NotificationSchedulePlanner.planRemindersForInstance(instance, today, prefs, now, zone)

        assertEquals(1, slots.size)
        assertEquals(millisAt(10, 0), slots.first().triggerAtMillis)
        assertEquals(0, slots.first().advanceMinutes)
    }

    @Test
    fun `skips all triggers for completed or omitted instances`() {
        val completed = DailyInstance(
            id = "done_1",
            target = null,
            scheduledDate = today.toEpochDay(),
            titleSnapshot = "Meditación",
            descriptionSnapshot = "",
            plannedStartTime = 12 * 60,
            status = DailyInstanceStatus.COMPLETED,
            role = DailyInstanceRole.ACTIVITY
        )
        val omitted = completed.copy(id = "omit_1", status = DailyInstanceStatus.OMITTED)
        val now = millisAt(8, 0)
        val prefs = NotificationPreferences()

        assertTrue(NotificationSchedulePlanner.planRemindersForInstance(completed, today, prefs, now, zone).isEmpty())
        assertTrue(NotificationSchedulePlanner.planRemindersForInstance(omitted, today, prefs, now, zone).isEmpty())
    }

    @Test
    fun `check-in rolls forward to next day once scheduled hour has passed`() {
        val afterMidday = LocalDateTime.of(2026, 12, 9, 14, 5)
        val nextMiddayMillis = NotificationSchedulePlanner.computeNextCheckInTriggerMillis(14, 0, afterMidday, zone)

        val expectedTomorrow = millisAt(14, 0, today.plusDays(1))
        assertEquals(expectedTomorrow, nextMiddayMillis)

        val beforeEvening = LocalDateTime.of(2026, 12, 9, 20, 0)
        val tonightMillis = NotificationSchedulePlanner.computeNextCheckInTriggerMillis(21, 0, beforeEvening, zone)
        assertEquals(millisAt(21, 0, today), tonightMillis)
    }
}
