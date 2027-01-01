package com.git.note.ui.screen.git.conflict

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
            onOpenInEditor = { path ->
                navigator.navigateTo(EditorDestination(relativePath = path, startInEdit = true))
            },
            onMarkResolved = coordinator::onMarkResolved,
            onCompleteMerge = coordinator::onCompleteMerge,
            onAbortRequest = coordinator::onAbortRequest,
            onAbortConfirm = coordinator::onAbortConfirm,
            onAbortDismiss = coordinator::onAbortDismiss,
            onMessageShown = coordinator::onMessageShown,
        )
    }
}
