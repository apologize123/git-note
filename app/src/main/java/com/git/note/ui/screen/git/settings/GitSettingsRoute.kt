package com.git.note.ui.screen.git.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import com.git.note.ui.screen.git.config.GitConfigDestination
import com.git.note.ui.screen.git.conflict.GitConflictDestination
import org.koin.compose.koinInject

@Composable
fun GitSettingsRoute(
    coordinator: GitSettingsCoordinator = rememberGitSettingsCoordinator()
) {
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(GitSettingsState())
    val actions = rememberGitSettingsActions(coordinator)
    GitSettingsScreen(uiState, actions)
}

@Composable
fun rememberGitSettingsActions(coordinator: GitSettingsCoordinator): GitSettingsActions {
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        GitSettingsActions(
            onBack = { navigator.navigateBack() },
            onEditConfig = { navigator.navigateTo(GitConfigDestination) },
            onSyncNow = coordinator::onSyncNow,
            onDisconnectRequest = coordinator::onDisconnectRequest,
            onDisconnectConfirm = coordinator::onDisconnectConfirm,
            onOpenConflicts = { navigator.navigateTo(GitConflictDestination) },
            onAdoptRemoteRequest = coordinator::onAdoptRemoteRequest,
            onAdoptRemoteConfirm = coordinator::onAdoptRemoteConfirm,
            onAdoptLocalRequest = coordinator::onAdoptLocalRequest,
            onAdoptLocalConfirm = coordinator::onAdoptLocalConfirm,
            onDialogDismiss = coordinator::onDialogDismiss,
            onMessageShown = coordinator::onMessageShown,
            onBackgroundSyncEnabledChange = coordinator::onBackgroundSyncEnabledChange,
            onSyncIntervalChange = coordinator::onSyncIntervalChange,
            onWifiOnlyChange = coordinator::onWifiOnlyChange,
        )
    }
}
