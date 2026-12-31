package com.git.note.ui.screen.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import com.git.note.ui.screen.settings.SettingsDestination
import org.koin.compose.koinInject


@Composable
fun NotesRoute(
    coordinator: NotesCoordinator = rememberNotesCoordinator()
) {
    // State observing and declarations
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(NotesState())

    // UI Actions
    val actions = rememberNotesActions(coordinator)

    // UI Rendering
    NotesScreen(uiState, actions)
}


@Composable
fun rememberNotesActions(coordinator: NotesCoordinator): NotesActions {
    // 跳转方法统一在 Actions 中注入
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        NotesActions(
            onOpenNotes = { navigator.navigateTo(NotesDestination) },
            onOpenSettings = { navigator.navigateTo(SettingsDestination) },
            onSelectFolder = coordinator::onSelectFolder,
            onAddNote = coordinator::onAddNote,
            onRequestCreateFolder = coordinator::onRequestCreateFolder,
            onRequestRenameFolder = coordinator::onRequestRenameFolder,
            onRequestDeleteFolder = coordinator::onRequestDeleteFolder,
            onDialogInputChange = coordinator::onDialogInputChange,
            onConfirmDialog = coordinator::onConfirmDialog,
            onDismissDialog = coordinator::onDismissDialog,
            onMessageShown = coordinator::onMessageShown
        )
    }
}
