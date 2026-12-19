package com.alan.routineos.feature.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun AccountRoute(
    viewModel: AccountViewModel = hiltViewModel(),
    onBack: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    AccountScreen(
        uiState = uiState,
        onEditProfileClick = viewModel::onEditProfileClick,
        onSaveProfile = viewModel::onSaveProfile,
        onSettingClick = viewModel::onSettingClick,
        onToggleCalendarProject = viewModel::onToggleCalendarProject,
        onToggleCalendarConflicts = viewModel::onToggleCalendarConflicts,
        onSyncCalendarNow = viewModel::onSyncCalendarNow,
        onDisconnectCalendar = viewModel::onDisconnectCalendar,
        onConnectCalendar = viewModel::onConnectCalendar,
        onSelectAccent = viewModel::onUpdateAppearance,
        onSaveNotifications = viewModel::onUpdateNotifications,
        onSendTestNotification = viewModel::onSendTestNotification,
        onToggleHighContrast = viewModel::onToggleHighContrast,
        onToggleHapticFeedback = viewModel::onToggleHapticFeedback,
        onExportData = viewModel::onExportData,
        onClearHistory = viewModel::onClearHistory,
        onLogoutClick = viewModel::onLogoutClick,
        onConfirmLogout = viewModel::onConfirmLogout,
        onSignInWithGoogle = viewModel::onSignInWithGoogle,
        onEmailLogin = viewModel::onEmailLogin,
        onEmailRegister = viewModel::onEmailRegister,
        onDismissDialog = viewModel::onDismissDialog,
        onClearToast = viewModel::onClearToast,
        onBack = onBack,
        bottomBar = bottomBar
    )
}
