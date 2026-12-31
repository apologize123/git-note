package com.git.note.ui.screen.index

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import org.koin.compose.koinInject

@Composable
fun IndexSettingsRoute(
    coordinator: IndexSettingsCoordinator = rememberIndexSettingsCoordinator()
) {
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(IndexSettingsState())
    val actions = rememberIndexSettingsActions(coordinator)
    IndexSettingsScreen(uiState, actions)
}

@Composable
fun rememberIndexSettingsActions(coordinator: IndexSettingsCoordinator): IndexSettingsActions {
    // 跳转方法统一在 Actions 中注入
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        IndexSettingsActions(
            onBack = { navigator.navigateBack() },
            onAutoRebuildEnabledChange = coordinator::onAutoRebuildEnabledChange,
            onAutoRebuildTimingChange = coordinator::onAutoRebuildTimingChange,
            onRequestRebuild = coordinator::onRequestRebuild,
            onDismissRebuildConfirm = coordinator::onDismissRebuildConfirm,
            onConfirmRebuild = coordinator::onConfirmRebuild,
            onMessageShown = coordinator::onMessageShown
        )
    }
}
