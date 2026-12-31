package com.git.note.ui.screen.font

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import org.koin.compose.koinInject

@Composable
fun FontSettingsRoute(
    coordinator: FontSettingsCoordinator = rememberFontSettingsCoordinator()
) {
    // State observing and declarations
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(FontSettingsState())

    // UI Actions
    val actions = rememberFontSettingsActions(coordinator)

    // UI Rendering
    FontSettingsScreen(uiState, actions)
}

@Composable
fun rememberFontSettingsActions(coordinator: FontSettingsCoordinator): FontSettingsActions {
    // 跳转方法统一在 Actions 中注入
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        FontSettingsActions(
            onBack = { navigator.navigateBack() },
            onEditorFontSizeChange = coordinator::onEditorFontSizeChange,
            onPreviewBodyFontSizeChange = coordinator::onPreviewBodyFontSizeChange,
            onPreviewHeadingFontSizeChange = coordinator::onPreviewHeadingFontSizeChange,
            onResetFontSizes = coordinator::onResetFontSizes
        )
    }
}
