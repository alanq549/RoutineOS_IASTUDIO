package com.alan.routineos.core.notification

import com.alan.routineos.domain.model.DailyInstance
import com.alan.routineos.domain.model.HierarchicalTimelineEntry
import com.alan.routineos.domain.usecase.GetHierarchicalTimelineUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoutineNotificationSyncCoordinator @Inject constructor(
    private val getHierarchicalTimelineUseCase: GetHierarchicalTimelineUseCase,
    private val prefsRepository: NotificationPreferencesRepository,
    private val alarmScheduler: RoutineAlarmScheduler
) {
    private val syncMutex = Mutex()
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun triggerAsyncSync() {
        backgroundScope.launch {
            runCatching { syncUpcoming() }
        }
    }

    suspend fun syncUpcoming() {
        syncMutex.withLock {
            val prefs = prefsRepository.currentPreferences()
            val today = LocalDate.now()
            val dates = listOf(today, today.plusDays(1))

            dates.forEach { date ->
                val entries = getHierarchicalTimelineUseCase(date).firstOrNull().orEmpty()
                val instances = collectAllInstances(entries)
                alarmScheduler.syncInstanceReminders(
                    instances = instances,
                    date = date,
                    prefs = prefs
                )
            }

            alarmScheduler.scheduleDailyCheckIns(prefs = prefs)
        }
    }

    private fun collectAllInstances(entries: List<HierarchicalTimelineEntry>): List<DailyInstance> {
        val result = mutableListOf<DailyInstance>()
        fun collect(items: List<HierarchicalTimelineEntry>) {
            items.forEach { item ->
                result.add(item.root.instance)
                collect(item.children)
                collect(item.associatedItems)
            }
        }
        collect(entries)
        return result
    }
}
