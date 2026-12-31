package com.git.note.ui.screen.index

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

class IndexSettingsCoordinator(
    val viewModel: IndexSettingsViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onAutoRebuildEnabledChange(enabled: Boolean) = viewModel.setAutoRebuildEnabled(enabled)

    fun onAutoRebuildTimingChange(timing: com.git.note.data.AutoRebuildTiming) =
        viewModel.setAutoRebuildTiming(timing)

    fun onRequestRebuild() = viewModel.requestRebuild()

    fun onDismissRebuildConfirm() = viewModel.dismissRebuildConfirm()

    fun onConfirmRebuild() = viewModel.confirmRebuild()

    fun onMessageShown() = viewModel.messageShown()
}

@Composable
fun rememberIndexSettingsCoordinator(
    viewModel: IndexSettingsViewModel = koinViewModel()
): IndexSettingsCoordinator {
    return remember(viewModel) {
        IndexSettingsCoordinator(viewModel = viewModel)
    }
}
