package com.git.note.ui.screen.git.conflict

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import com.git.note.ui.screen.editor.EditorDestination
import org.koin.compose.koinInject

@Composable
fun GitConflictRoute(
    coordinator: GitConflictCoordinator = rememberGitConflictCoordinator()
) {
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(GitConflictState())
    val actions = rememberGitConflictActions(coordinator)

    // 从编辑器返回时刷新冲突状态（编辑冲突文件后可能已移除冲突标记）
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        coordinator.onRefresh()
    }

    // 完成合并或放弃合并成功后返回上一页
    LaunchedEffect(uiState.exitEvent) {
        if (uiState.exitEvent != null) {
            actions.onExitHandled()
        }
    }

    GitConflictScreen(uiState, actions)
}

@Composable
fun rememberGitConflictActions(coordinator: GitConflictCoordinator): GitConflictActions {
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        GitConflictActions(
            onBack = { navigator.navigateBack() },
            onKeepLocal = coordinator::onKeepLocal,
            onKeepRemote = coordinator::onKeepRemote,
            onConfirmSide = coordinator::onConfirmSide,
            onDismissSide = coordinator::onDismissSide,
            onOpenInEditor = { path ->
                navigator.navigateTo(
                    EditorDestination(
                        relativePath = path,
                        startInEdit = true,
                        preserveFileName = true
                    )
                )
            },
            onMarkResolved = coordinator::onMarkResolved,
            onCompleteMerge = coordinator::onCompleteMerge,
            onAbortRequest = coordinator::onAbortRequest,
            onAbortConfirm = coordinator::onAbortConfirm,
            onAbortDismiss = coordinator::onAbortDismiss,
            onExitHandled = {
                coordinator.onExitEventHandled()
                navigator.navigateBack()
            },
            onMessageShown = coordinator::onMessageShown,
        )
    }
}
