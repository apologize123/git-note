package com.git.note.ui.screen.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

/**
 * Screen's coordinator which is responsible for handling actions from the UI layer
 * and one-shot actions based on the new UI state
 */
class SettingsCoordinator(
    val viewModel: SettingsViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun showAbout() = viewModel.showAbout()

    fun dismissAbout() = viewModel.dismissAbout()

    fun showAutoSaveDialog() = viewModel.showAutoSaveDialog()

    fun dismissAutoSaveDialog() = viewModel.dismissAutoSaveDialog()

    fun onAutoSaveEnabledChange(enabled: Boolean) = viewModel.setAutoSaveEnabled(enabled)

    fun onAutoSaveDelayChange(delayMs: Long) = viewModel.setAutoSaveDelayMs(delayMs)

    fun showImageDirDialog() = viewModel.showImageDirDialog()

    fun dismissImageDirDialog() = viewModel.dismissImageDirDialog()

    fun onImageDirInputChange(input: String) = viewModel.updateImageDirInput(input)

    fun confirmImageDir() = viewModel.confirmImageDir()
}

@Composable
fun rememberSettingsCoordinator(
    viewModel: SettingsViewModel = koinViewModel()
): SettingsCoordinator {
    return remember(viewModel) {
        SettingsCoordinator(
            viewModel = viewModel
        )
    }
}
