package com.alan.routineos.feature.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun TodayRoute(
    viewModel: TodayViewModel = hiltViewModel(),
    onNavigateToAccount: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    TodayScreen(
        uiState = uiState,
        onAction = viewModel::onActionTriggered,
        onExpandClick = viewModel::toggleExpand,
        onMetadataCaptured = viewModel::onMetadataCaptured,
        onCloseCapture = viewModel::onCloseCapture,
        onAddAdHoc = { title, role, start, end, deadline, isAlarm, reminderRel -> 
            viewModel.onAddAdHoc(title, role, start, end, deadline, null, isAlarm, reminderRel) 
        },
        onEditSpontaneous = viewModel::onEditSpontaneous,
        onDismissSpontaneousEditor = viewModel::onDismissSpontaneousEditor,
        onDeleteInstance = viewModel::onDeleteInstance,
        onUpdateInstanceTitle = viewModel::onUpdateInstanceTitle,
        onUpdateInstanceSchedule = viewModel::onUpdateInstanceSchedule,
        onUpdateInstanceRole = viewModel::onUpdateInstanceRole,
        onUpdateInstanceReminder = viewModel::onUpdateInstanceReminder,
        onUpdateInstanceAlarm = viewModel::onUpdateInstanceAlarm,
        onConfirmPendingMove = viewModel::onConfirmPendingMove,
        onCancelPendingMove = viewModel::onCancelPendingMove,
        uiEvent = viewModel.uiEvent,
        onNavigateToAccount = onNavigateToAccount,
        bottomBar = bottomBar
    )
}
