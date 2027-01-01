package com.git.note.ui.screen.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import com.git.note.ui.screen.editor.EditorDestination
import com.git.note.ui.screen.git.conflict.GitConflictDestination
import com.git.note.ui.screen.git.settings.GitSettingsDestination
import com.git.note.ui.screen.search.SearchDestination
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

    // 从编辑器/设置页返回时刷新列表（标题、修改时间、存储位置等可能已变化）
    // 同时清理离开期间残留的旧提示，避免返回列表时误弹“同步完成”等 snackbar
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        coordinator.onScreenResumed()
        coordinator.onRefresh()
    }

    // 处理一次性打开请求（如新建笔记后直接进入编辑器）
    LaunchedEffect(uiState.pendingOpen) {
        val request = uiState.pendingOpen ?: return@LaunchedEffect
        actions.onOpenPendingNote(request)
        actions.onPendingOpenHandled()
    }

    // 顶栏同步按钮触发的跳转（Git 配置页 / 冲突解决页）
    LaunchedEffect(uiState.pendingSyncNav) {
        when (uiState.pendingSyncNav) {
            SyncNavTarget.GIT_SETTINGS -> actions.onOpenGitSettings()
            SyncNavTarget.GIT_CONFLICT -> actions.onOpenGitConflict()
            null -> return@LaunchedEffect
        }
        actions.onSyncNavHandled()
    }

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
            onOpenSearch = { navigator.navigateTo(SearchDestination) },
            onSyncClick = coordinator::onSyncClick,
            onSyncNavHandled = coordinator::onSyncNavHandled,
            onOpenGitSettings = { navigator.navigateTo(GitSettingsDestination()) },
            onOpenGitConflict = { navigator.navigateTo(GitConflictDestination) },
            onSelectFolder = coordinator::onSelectFolder,
            onAddNote = coordinator::onAddNote,
            onOpenNote = { relativePath -> navigator.navigateTo(EditorDestination(relativePath)) },
            onOpenPendingNote = { request ->
                navigator.navigateTo(
                    EditorDestination(
                        relativePath = request.relativePath,
                        startInEdit = request.startInEdit
                    )
                )
            },
            onPendingOpenHandled = coordinator::onPendingOpenHandled,
            onRequestCreateFolder = coordinator::onRequestCreateFolder,
            onRequestRenameFolder = coordinator::onRequestRenameFolder,
            onRequestDeleteFolder = coordinator::onRequestDeleteFolder,
            onDialogInputChange = coordinator::onDialogInputChange,
            onConfirmDialog = coordinator::onConfirmDialog,
            onDismissDialog = coordinator::onDismissDialog,
            onTogglePinNote = coordinator::onTogglePinNote,
            onRequestRenameNote = coordinator::onRequestRenameNote,
            onRequestMoveNote = coordinator::onRequestMoveNote,
            onRequestDeleteNote = coordinator::onRequestDeleteNote,
            onNoteDialogInputChange = coordinator::onNoteDialogInputChange,
            onNoteDialogTargetFolderChange = coordinator::onNoteDialogTargetFolderChange,
            onConfirmNoteDialog = coordinator::onConfirmNoteDialog,
            onDismissNoteDialog = coordinator::onDismissNoteDialog,
            onMessageShown = coordinator::onMessageShown
        )
    }
}
