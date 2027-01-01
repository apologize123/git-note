package com.git.note.ui.screen.git.config

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import org.koin.compose.koinInject

@Composable
fun GitConfigRoute(
    coordinator: GitConfigCoordinator = rememberGitConfigCoordinator()
) {
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(GitConfigState())
    val actions = rememberGitConfigActions(coordinator)

    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            actions.onSavedHandled()
            actions.onBack()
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
            onSavedHandled = coordinator::onSavedHandled,
        )
    }
}
