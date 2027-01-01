package com.git.note.ui.screen.git.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

class GitSettingsCoordinator(
    val viewModel: GitSettingsViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onUrlChange(value: String) = viewModel.updateForm { it.copy(remoteUrl = value) }
    fun onAuthTypeChange(type: com.git.note.data.git.GitAuthType) =
        viewModel.updateForm { it.copy(authType = type, secret = "") }
    fun onUsernameChange(value: String) = viewModel.updateForm { it.copy(username = value) }
    fun onAuthorNameChange(value: String) = viewModel.updateForm { it.copy(authorName = value) }
    fun onCommitMessageChange(value: String) = viewModel.updateForm { it.copy(commitMessage = value) }
    fun onSecretChange(value: String) = viewModel.updateForm { it.copy(secret = value) }
    fun onBranchSelect(branch: String) =
        viewModel.updateForm(invalidateTest = false) { it.copy(branch = branch) }
    fun onAutoSyncChange(enabled: Boolean) =
        viewModel.updateForm(invalidateTest = false) { it.copy(autoSyncOnSave = enabled) }
    fun onTestConnection() = viewModel.testConnection()
    fun onSave() = viewModel.save()
    fun onEditConfig() = viewModel.editConfig()
    fun onCancelEdit() = viewModel.cancelEdit()
    fun onSyncNow() = viewModel.syncNow()
    fun onDisconnectRequest() = viewModel.showDialog(GitSettingsDialog.Disconnect)
    fun onDisconnectConfirm() = viewModel.disconnect()
    fun onBranchSwitchConfirm() = viewModel.confirmBranchSwitch()
    fun onAdoptRemoteRequest() = viewModel.showDialog(GitSettingsDialog.AdoptRemote)
    fun onAdoptRemoteConfirm() = viewModel.adoptRemote()
    fun onAdoptLocalRequest() = viewModel.showDialog(GitSettingsDialog.AdoptLocal)
    fun onAdoptLocalConfirm() = viewModel.adoptLocal()
    fun onDialogDismiss() = viewModel.dismissDialog()
    fun onMessageShown() = viewModel.messageShown()
    fun onBackgroundSyncEnabledChange(enabled: Boolean) = viewModel.setBackgroundSyncEnabled(enabled)
    fun onSyncIntervalChange(minutes: Long) = viewModel.setSyncIntervalMinutes(minutes)
    fun onWifiOnlyChange(wifiOnly: Boolean) = viewModel.setWifiOnly(wifiOnly)
}

@Composable
fun rememberGitSettingsCoordinator(
    viewModel: GitSettingsViewModel = koinViewModel()
): GitSettingsCoordinator {
    return remember(viewModel) {
        GitSettingsCoordinator(viewModel = viewModel)
    }
}
