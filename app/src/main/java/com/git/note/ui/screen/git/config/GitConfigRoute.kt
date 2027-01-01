package com.git.note.ui.screen.git.config

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import com.git.note.ui.screen.git.conflict.GitConflictDestination
import com.git.note.ui.screen.git.settings.GitSettingsDestination
import org.koin.compose.koinInject

@Composable
fun GitConfigRoute(
    coordinator: GitConfigCoordinator = rememberGitConfigCoordinator()
) {
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(GitConfigState())
    val actions = rememberGitConfigActions(coordinator)

    LaunchedEffect(uiState.exit) {
        when (uiState.exit) {
            GitConfigExit.CONFLICT -> {
                actions.onExitHandled()
                actions.onOpenConflictsReplacingSelf()
            }
            GitConfigExit.SYNC_STATUS -> {
                actions.onExitHandled()
                actions.onOpenSyncReplacingSelf()
            }
            GitConfigExit.BACK -> {
                actions.onExitHandled()
                actions.onBack()
            }
            null -> Unit
        }
    }

    GitConfigScreen(uiState, actions)
}

@Composable
fun rememberGitConfigActions(coordinator: GitConfigCoordinator): GitConfigActions {
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        GitConfigActions(
            onBack = { navigator.navigateBack() },
            onUrlChange = coordinator::onUrlChange,
            onUseHttpChange = coordinator::onUseHttpChange,
            onAuthTypeChange = coordinator::onAuthTypeChange,
            onUsernameChange = coordinator::onUsernameChange,
            onAuthorNameChange = coordinator::onAuthorNameChange,
            onCommitMessageChange = coordinator::onCommitMessageChange,
            onCertificateChange = coordinator::onCertificateChange,
            onSecretChange = coordinator::onSecretChange,
            onToggleSecretVisibility = coordinator::onToggleSecretVisibility,
            onBranchSelect = coordinator::onBranchSelect,
            onAutoSyncChange = coordinator::onAutoSyncChange,
            onTestConnection = coordinator::onTestConnection,
            onSave = coordinator::onSave,
            onBranchSwitchConfirm = coordinator::onBranchSwitchConfirm,
            onDialogDismiss = coordinator::onDialogDismiss,
            onMessageShown = coordinator::onMessageShown,
            onExitHandled = coordinator::onExitHandled,
            onOpenConflictsReplacingSelf = {
                navigator.replaceCurrent(GitConflictDestination)
            },
            onOpenSyncReplacingSelf = {
                navigator.replaceCurrent(GitSettingsDestination())
            },
        )
    }
}
