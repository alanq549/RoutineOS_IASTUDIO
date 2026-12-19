package com.alan.routineos

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.alan.routineos.core.notification.DailyRoutineSyncWorker
import com.alan.routineos.core.notification.RoutineNotificationSyncCoordinator
import com.alan.routineos.data.local.dao.*
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class RoutineApp : Application(), Configuration.Provider {

    @Inject
    lateinit var definitionDao: ActivityDefinitionDao

    @Inject
    lateinit var nodeDao: ActivityNodeDao

    @Inject
    lateinit var ruleDao: ScheduleRuleDao

    @Inject
    lateinit var metaDao: MetadataSchemaDao

    @Inject
    lateinit var systemDao: SystemDao

    @Inject
    lateinit var calendarSyncManager: com.alan.routineos.data.calendar.GoogleCalendarSyncManager

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var notificationSyncCoordinator: RoutineNotificationSyncCoordinator

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        calendarSyncManager.startAutoSync()
        notificationSyncCoordinator.triggerAsyncSync()

        val periodicSyncRequest = PeriodicWorkRequestBuilder<DailyRoutineSyncWorker>(
            6, TimeUnit.HOURS
        ).build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "routine_daily_notification_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            periodicSyncRequest
        )
    }
}
