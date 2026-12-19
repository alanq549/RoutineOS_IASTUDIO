package com.alan.routineos.core.notification

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alan.routineos.feature.account.model.NotificationPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private val Context.notificationPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "routine_notification_prefs"
)

@Singleton
class NotificationPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _preferences = MutableStateFlow(NotificationPreferences())
    val preferences: StateFlow<NotificationPreferences> = _preferences.asStateFlow()

    init {
        scope.launch {
            context.notificationPrefsDataStore.data.collect { prefs ->
                _preferences.value = prefs.toDomain()
            }
        }
    }

    fun currentPreferencesSync(): NotificationPreferences = _preferences.value

    suspend fun currentPreferences(): NotificationPreferences {
        val prefs = context.notificationPrefsDataStore.data.first().toDomain()
        _preferences.value = prefs
        return prefs
    }

    suspend fun updatePreferences(updated: NotificationPreferences) {
        _preferences.value = updated
        context.notificationPrefsDataStore.edit { store ->
            store[KEY_REMINDER_ALARMS] = updated.reminderAlarms
            store[KEY_EXACT_START_ALERT] = updated.exactStartAlert
            store[KEY_ADVANCE_NOTICE] = updated.routineAdvanceNotice
            store[KEY_ADVANCE_MINUTES] = updated.advanceNoticeMinutes
            store[KEY_HAPTIC_FEEDBACK] = updated.hapticFeedback
            store[KEY_MORNING_BRIEFING] = updated.morningBriefing
            store[KEY_MIDDAY_CHECKIN] = updated.middayCheckIn
            store[KEY_EVENING_REVIEW] = updated.eveningReview
        }
    }

    private fun Preferences.toDomain(): NotificationPreferences {
        return NotificationPreferences(
            reminderAlarms = this[KEY_REMINDER_ALARMS] ?: true,
            exactStartAlert = this[KEY_EXACT_START_ALERT] ?: true,
            routineAdvanceNotice = this[KEY_ADVANCE_NOTICE] ?: true,
            advanceNoticeMinutes = this[KEY_ADVANCE_MINUTES] ?: 15,
            hapticFeedback = this[KEY_HAPTIC_FEEDBACK] ?: true,
            morningBriefing = this[KEY_MORNING_BRIEFING] ?: true,
            middayCheckIn = this[KEY_MIDDAY_CHECKIN] ?: true,
            eveningReview = this[KEY_EVENING_REVIEW] ?: true
        )
    }

    companion object {
        private val KEY_REMINDER_ALARMS = booleanPreferencesKey("reminder_alarms")
        private val KEY_EXACT_START_ALERT = booleanPreferencesKey("exact_start_alert")
        private val KEY_ADVANCE_NOTICE = booleanPreferencesKey("advance_notice")
        private val KEY_ADVANCE_MINUTES = intPreferencesKey("advance_minutes")
        private val KEY_HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        private val KEY_MORNING_BRIEFING = booleanPreferencesKey("morning_briefing")
        private val KEY_MIDDAY_CHECKIN = booleanPreferencesKey("midday_checkin")
        private val KEY_EVENING_REVIEW = booleanPreferencesKey("evening_review")
    }
}
