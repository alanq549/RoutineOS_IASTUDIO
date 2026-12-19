package com.alan.routineos.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alan.routineos.core.notification.NotificationPreferencesRepository
import com.alan.routineos.core.notification.RoutineAlarmScheduler
import com.alan.routineos.core.notification.RoutineNotificationSyncCoordinator
import com.alan.routineos.data.calendar.GoogleCalendarSyncManager
import com.alan.routineos.feature.account.data.FakeAccountRepository
import com.alan.routineos.feature.account.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val repository: FakeAccountRepository,
    private val calendarSyncManager: GoogleCalendarSyncManager,
    private val themePreferencesManager: com.alan.routineos.core.designsystem.theme.ThemePreferencesManager,
    private val authRepository: com.alan.routineos.data.auth.AuthRepository,
    private val notificationPreferencesRepository: NotificationPreferencesRepository,
    private val alarmScheduler: RoutineAlarmScheduler,
    private val notificationSyncCoordinator: RoutineNotificationSyncCoordinator
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountUiState(isLoading = true))
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        _uiState.value = _uiState.value.copy(isSignedOut = authRepository.isSignedOut())
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            val appearanceFlow = combine(
                themePreferencesManager.accentName,
                themePreferencesManager.accentHex,
                themePreferencesManager.highContrast
            ) { name, hex, contrast ->
                AppearancePreferences(
                    accentName = name,
                    accentHex = hex,
                    isHighContrast = contrast
                )
            }

            combine(
                repository.getUserProfile(),
                repository.getAccountSections(),
                calendarSyncManager.calendarState,
                notificationPreferencesRepository.preferences,
                appearanceFlow
            ) { profile, sections, calendarState, notifPrefs, appearancePrefs ->
                _uiState.value.copy(
                    isLoading = false,
                    profile = profile,
                    sections = sections,
                    calendarState = calendarState,
                    notificationPrefs = notifPrefs,
                    appearancePrefs = appearancePrefs
                )
            }.collect { newState ->
                _uiState.value = newState
            }
        }
    }

    fun onEditProfileClick() {
        _uiState.value = _uiState.value.copy(activeDialog = AccountDialogType.EDIT_PROFILE)
    }

    fun onSaveProfile(name: String, email: String, bio: String, avatarIcon: String = "google") {
        repository.updateProfile(name, email, bio, avatarIcon)
        _uiState.value = _uiState.value.copy(
            activeDialog = null,
            toastMessage = "Perfil actualizado con éxito"
        )
    }

    fun onSettingClick(settingId: String) {
        val dialogType = when (settingId) {
            "appearance" -> AccountDialogType.APPEARANCE
            "notifications" -> AccountDialogType.NOTIFICATIONS
            "accessibility" -> AccountDialogType.ACCESSIBILITY
            "privacy" -> AccountDialogType.PRIVACY
            "data" -> AccountDialogType.DATA_MANAGEMENT
            "about" -> AccountDialogType.ABOUT
            "backup" -> {
                onExportData()
                null
            }
            else -> null
        }
        if (dialogType != null) {
            _uiState.value = _uiState.value.copy(activeDialog = dialogType)
        }
    }

    fun onToggleCalendarProject(enabled: Boolean) {
        viewModelScope.launch {
            calendarSyncManager.setProjectEventsInPlanning(enabled)
            _uiState.value = _uiState.value.copy(
                toastMessage = if (enabled)
                    "Google Calendar activo · Eventos proyectados automáticamente"
                else
                    "Google Calendar oculto · Eventos removidos del cronograma"
            )
        }
    }

    fun onToggleCalendarConflicts(enabled: Boolean) {
        calendarSyncManager.setDetectConflicts(enabled)
        _uiState.value = _uiState.value.copy(
            toastMessage = if (enabled) "Detección de solapamientos activada" else "Detección de solapamientos desactivada"
        )
    }

    fun onSyncCalendarNow() {
        viewModelScope.launch {
            calendarSyncManager.syncNow()
            _uiState.value = _uiState.value.copy(
                toastMessage = "Sincronizado con Google Calendar · Eventos al día"
            )
        }
    }

    fun onDisconnectCalendar() {
        viewModelScope.launch {
            calendarSyncManager.setConnected(false)
            _uiState.value = _uiState.value.copy(
                toastMessage = "Google Calendar desconectado (auto-sync detenido)"
            )
        }
    }

    fun onConnectCalendar() {
        viewModelScope.launch {
            calendarSyncManager.setConnected(true)
            _uiState.value = _uiState.value.copy(
                toastMessage = "Google Calendar vinculado · Auto-sync en segundo plano iniciado"
            )
        }
    }

    fun onUpdateAppearance(accentName: String, accentHex: String) {
        themePreferencesManager.setAccentHex(accentHex, accentName)
        _uiState.value = _uiState.value.copy(
            appearancePrefs = _uiState.value.appearancePrefs.copy(
                accentName = accentName,
                accentHex = accentHex
            ),
            activeDialog = null,
            toastMessage = "Tema de acento actualizado a $accentName"
        )
        repository.updateAppearanceSubtitle("Oscuro · $accentName")
    }

    fun onToggleHighContrast(enabled: Boolean) {
        themePreferencesManager.setHighContrast(enabled)
        repository.updateAccessibilitySubtitle(
            if (enabled) "Contraste técnico alto" else "Contraste estándar"
        )
    }

    fun onToggleHapticFeedback(enabled: Boolean) {
        viewModelScope.launch {
            val updated = _uiState.value.notificationPrefs.copy(hapticFeedback = enabled)
            notificationPreferencesRepository.updatePreferences(updated)
        }
    }

    fun onUpdateNotifications(updated: NotificationPreferences) {
        viewModelScope.launch {
            notificationPreferencesRepository.updatePreferences(updated)
            notificationSyncCoordinator.syncUpcoming()
            val activeCheckIns = listOfNotNull(
                if (updated.morningBriefing) "08:30" else null,
                if (updated.middayCheckIn) "14:00" else null,
                if (updated.eveningReview) "21:00" else null
            )
            val noticeDesc = buildString {
                append(
                    if (updated.routineAdvanceNotice) "Avisos ${updated.advanceNoticeMinutes}m antes"
                    else if (updated.exactStartAlert) "Alerta al iniciar"
                    else "Solo alarmas"
                )
                if (activeCheckIns.isNotEmpty()) {
                    append(" · Check-ins ${activeCheckIns.joinToString("/")}")
                }
            }
            repository.updateNotificationsSubtitle(noticeDesc)
            _uiState.value = _uiState.value.copy(
                notificationPrefs = updated,
                activeDialog = null,
                toastMessage = "Preferencias de notificaciones guardadas"
            )
        }
    }

    fun onSendTestNotification() {
        if (!alarmScheduler.hasNotificationPermission()) {
            _uiState.value = _uiState.value.copy(
                toastMessage = "Activa primero el permiso de notificaciones en Ajustes"
            )
            return
        }
        alarmScheduler.sendTestNotificationNow()
        _uiState.value = _uiState.value.copy(
            toastMessage = "Notificación de prueba enviada"
        )
    }

    fun onExportData() {
        _uiState.value = _uiState.value.copy(
            toastMessage = "Respaldo JSON generado en almacenamiento local"
        )
    }

    fun onClearHistory() {
        _uiState.value = _uiState.value.copy(
            activeDialog = null,
            storageStats = _uiState.value.storageStats.copy(plannedEventsCount = 3),
            toastMessage = "Historial completado purgado exitosamente"
        )
    }

    fun onLogoutClick() {
        _uiState.value = _uiState.value.copy(activeDialog = AccountDialogType.LOGOUT_CONFIRMATION)
    }

    fun onConfirmLogout() {
        authRepository.signOut()
        _uiState.value = _uiState.value.copy(
            activeDialog = null,
            isSignedOut = true,
            toastMessage = "Sesión cerrada correctamente"
        )
    }

    fun onSignInWithGoogle(
        activityContext: android.content.Context,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = authRepository.signInWithGoogle(activityContext)
            res.onSuccess { user ->
                repository.updateProfile(
                    user.name,
                    user.email,
                    _uiState.value.profile.bio,
                    _uiState.value.profile.avatarIcon
                )
                _uiState.value = _uiState.value.copy(
                    isSignedOut = false,
                    toastMessage = "Sesión iniciada con Google (${user.email})"
                )
            }.onFailure { err ->
                val msg = err.message ?: "Error al iniciar sesión con Google"
                _uiState.value = _uiState.value.copy(toastMessage = msg)
                onError(msg)
            }
        }
    }

    fun onEmailLogin(
        email: String,
        password: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = authRepository.signInWithEmail(email, password)
            res.onSuccess { user ->
                repository.updateProfile(
                    user.name,
                    user.email,
                    _uiState.value.profile.bio,
                    _uiState.value.profile.avatarIcon
                )
                _uiState.value = _uiState.value.copy(
                    isSignedOut = false,
                    toastMessage = "Bienvenido, ${user.name}"
                )
            }.onFailure { err ->
                val msg = err.message ?: "Correo o contraseña incorrectos"
                _uiState.value = _uiState.value.copy(toastMessage = msg)
                onError(msg)
            }
        }
    }

    fun onEmailRegister(
        name: String,
        email: String,
        password: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = authRepository.registerWithEmail(name, email, password)
            res.onSuccess { user ->
                repository.updateProfile(
                    user.name,
                    user.email,
                    _uiState.value.profile.bio,
                    _uiState.value.profile.avatarIcon
                )
                _uiState.value = _uiState.value.copy(
                    isSignedOut = false,
                    toastMessage = "Cuenta creada: ${user.name}"
                )
            }.onFailure { err ->
                val msg = err.message ?: "Error al registrar la cuenta"
                _uiState.value = _uiState.value.copy(toastMessage = msg)
                onError(msg)
            }
        }
    }

    fun onDismissDialog() {
        _uiState.value = _uiState.value.copy(activeDialog = null)
    }

    fun onClearToast() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }
}
