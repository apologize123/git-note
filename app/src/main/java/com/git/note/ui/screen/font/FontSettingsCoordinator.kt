package com.git.note.ui.screen.font

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

/**
 * Screen's coordinator which is responsible for handling actions from the UI layer
 */
class FontSettingsCoordinator(
    val viewModel: FontSettingsViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onEditorFontSizeChange(sp: Float) = viewModel.setEditorFontSize(sp)

    fun onPreviewBodyFontSizeChange(sp: Float) = viewModel.setPreviewBodyFontSize(sp)

    fun onPreviewHeadingFontSizeChange(level: Int, sp: Float) =
        viewModel.setPreviewHeadingFontSize(level, sp)

    fun onResetFontSizes() = viewModel.resetFontSizes()
}

@Composable
fun rememberFontSettingsCoordinator(
    viewModel: FontSettingsViewModel = koinViewModel()
): FontSettingsCoordinator {
    return remember(viewModel) {
        FontSettingsCoordinator(
            viewModel = viewModel
        )
    }
}
