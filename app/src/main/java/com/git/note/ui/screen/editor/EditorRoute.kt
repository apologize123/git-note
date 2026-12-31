package com.git.note.ui.screen.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import org.koin.compose.koinInject

@Composable
fun EditorRoute(
    coordinator: EditorCoordinator = rememberEditorCoordinator()
) {
    // State observing and declarations
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(EditorState())

    // UI Actions
    val actions = rememberEditorActions(coordinator)

    // 页面进入后台时立即保存，避免丢失输入
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        actions.onSaveNow()
    }

    // UI Rendering
    EditorScreen(uiState, actions)
}

@Composable
fun rememberEditorActions(coordinator: EditorCoordinator): EditorActions {
    // 跳转方法统一在 Actions 中注入
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        EditorActions(
            onBack = { coordinator.onBack { navigator.navigateBack() } },
            onTextChange = coordinator::onTextChange,
            onCycleMode = coordinator::onCycleMode,
            onToolbarAction = coordinator::onToolbarAction,
            onImagePicked = coordinator::onImagePicked,
            onInsertImageLink = coordinator::onInsertImageLink,
            onSaveNow = coordinator::onSaveNow,
            onToggleTask = coordinator::onToggleTask,
            onMessageShown = coordinator::onMessageShown
        )
    }
}
