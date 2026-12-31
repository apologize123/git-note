package com.git.note.ui.screen.behavior

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import org.koin.compose.koinInject

@Composable
fun BehaviorSettingsRoute(
    coordinator: BehaviorSettingsCoordinator = rememberBehaviorSettingsCoordinator()
) {
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(BehaviorSettingsState())
    val actions = rememberBehaviorSettingsActions(coordinator)
    BehaviorSettingsScreen(uiState, actions)
}

@Composable
fun rememberBehaviorSettingsActions(coordinator: BehaviorSettingsCoordinator): BehaviorSettingsActions {
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        BehaviorSettingsActions(
            onBack = { navigator.navigateBack() },
            onAutoSaveEnabledChange = coordinator::onAutoSaveEnabledChange,
            onAutoSaveDelayChange = coordinator::onAutoSaveDelayChange,
            onBackgroundSyncEnabledChange = coordinator::onBackgroundSyncEnabledChange,
            onSyncIntervalChange = coordinator::onSyncIntervalChange,
            onWifiOnlyChange = coordinator::onWifiOnlyChange
        )
    }
}
