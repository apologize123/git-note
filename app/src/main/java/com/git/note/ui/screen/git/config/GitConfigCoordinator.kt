package com.git.note.ui.screen.git.config

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

class GitConfigCoordinator(
    val viewModel: GitConfigViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onUrlChange(value: String) = viewModel.onUrlChange(value)
    fun onUseHttpChange(useHttp: Boolean) = viewModel.onUseHttpChange(useHttp)
    fun onAuthTypeChange(type: com.git.note.data.git.GitAuthType) = viewModel.onAuthTypeChange(type)
    fun onUsernameChange(value: String) = viewModel.onUsernameChange(value)
    fun onAuthorNameChange(value: String) = viewModel.onAuthorNameChange(value)
    fun onCommitMessageChange(value: String) = viewModel.onCommitMessageChange(value)
    fun onCertificateChange(value: String) = viewModel.onCertificateChange(value)
    fun onSecretChange(value: String) = viewModel.onSecretChange(value)
    fun onToggleSecretVisibility() = viewModel.toggleSecretVisibility()
    fun onBranchSelect(branch: String) = viewModel.onBranchSelect(branch)
    fun onAutoSyncChange(enabled: Boolean) = viewModel.onAutoSyncChange(enabled)
    fun onTestConnection() = viewModel.testConnection()
    fun onSave() = viewModel.save()
    fun onBranchSwitchConfirm() = viewModel.confirmBranchSwitch()
    fun onDialogDismiss() = viewModel.dismissDialog()
    fun onMessageShown() = viewModel.messageShown()
    fun onSavedHandled() = viewModel.savedHandled()
}

@Composable
fun rememberGitConfigCoordinator(
    viewModel: GitConfigViewModel = koinViewModel()
): GitConfigCoordinator {
    return remember(viewModel) {
        GitConfigCoordinator(viewModel = viewModel)
    }
}
