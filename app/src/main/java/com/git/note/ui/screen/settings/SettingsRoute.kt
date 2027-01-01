package com.git.note.ui.screen.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import com.git.note.ui.screen.font.FontSettingsDestination
import com.git.note.ui.screen.git.config.GitConfigDestination
import com.git.note.ui.screen.git.settings.GitSettingsDestination
import com.git.note.ui.screen.index.IndexSettingsDestination
import com.git.note.ui.screen.toolbar.ToolbarSettingsDestination
import org.koin.compose.koinInject


@Composable
fun SettingsRoute(
    coordinator: SettingsCoordinator = rememberSettingsCoordinator()
) {
    // State observing and declarations
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(SettingsState())

    // UI Actions
    val actions = rememberSettingsActions(coordinator)

    // UI Rendering
    SettingsScreen(uiState, actions)
}


@Composable
fun rememberSettingsActions(coordinator: SettingsCoordinator): SettingsActions {
    // 跳转方法统一在 Actions 中注入
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        SettingsActions(
            onBack = { navigator.navigateBack() },
            onOpenToolbarSettings = { navigator.navigateTo(ToolbarSettingsDestination) },
            onOpenFontSettings = { navigator.navigateTo(FontSettingsDestination) },
            onShowAutoSaveDialog = coordinator::showAutoSaveDialog,
            onDismissAutoSaveDialog = coordinator::dismissAutoSaveDialog,
            onAutoSaveEnabledChange = coordinator::onAutoSaveEnabledChange,
            onAutoSaveDelayChange = coordinator::onAutoSaveDelayChange,
            onShowImageDirDialog = coordinator::showImageDirDialog,
            onDismissImageDirDialog = coordinator::dismissImageDirDialog,
            onImageDirInputChange = coordinator::onImageDirInputChange,
            onConfirmImageDir = coordinator::confirmImageDir,
            onOpenIndexSettings = { navigator.navigateTo(IndexSettingsDestination) },
            onOpenGitSettings = { navigator.navigateTo(GitSettingsDestination()) },
            onEditGitConfig = { navigator.navigateTo(GitConfigDestination) },
            onDisconnectGit = { navigator.navigateTo(GitSettingsDestination(requestDisconnect = true)) },
            onShowAbout = coordinator::showAbout,
            onDismissAbout = coordinator::dismissAbout
        )
    }
}
