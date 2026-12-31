package com.git.note.ui.screen.toolbar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import org.koin.compose.koinInject

@Composable
fun ToolbarSettingsRoute(
    coordinator: ToolbarSettingsCoordinator = rememberToolbarSettingsCoordinator()
) {
    // State observing and declarations
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(ToolbarSettingsState())

    // UI Actions
    val actions = rememberToolbarSettingsActions(coordinator)

    // UI Rendering
    ToolbarSettingsScreen(uiState, actions)
}

@Composable
fun rememberToolbarSettingsActions(coordinator: ToolbarSettingsCoordinator): ToolbarSettingsActions {
    // 跳转方法统一在 Actions 中注入
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        ToolbarSettingsActions(
            onBack = { navigator.navigateBack() },
            onToggleItem = coordinator::onToggleItem,
            onMoveItem = coordinator::onMoveItem,
            onResetDefaults = coordinator::onResetDefaults
        )
    }
}
