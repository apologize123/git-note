package com.git.note.ui.screen.git.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

class GitSettingsCoordinator(
    val viewModel: GitSettingsViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onSyncNow() = viewModel.syncNow()
    fun onDisconnectRequest() = viewModel.showDialog(GitSettingsDialog.Disconnect)
    fun onDisconnectConfirm() = viewModel.disconnect()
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
