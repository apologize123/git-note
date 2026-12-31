package com.git.note.ui.screen.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle


@Composable
fun AppRoute(
    coordinator: AppCoordinator = rememberAppCoordinator()
) {
    // State observing and declarations
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(AppState())

    // UI Actions
    val actions = rememberAppActions(coordinator)

    // UI Rendering
    AppScreen(uiState, actions)
}


@Composable
fun rememberAppActions(coordinator: AppCoordinator): AppActions {
    return remember(coordinator) {
        AppActions()
    }
}
