package com.git.note.ui.screen.toolbar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.git.note.ui.screen.editor.components.MarkdownAction
import org.koin.androidx.compose.koinViewModel

/**
 * Screen's coordinator which is responsible for handling actions from the UI layer
 */
class ToolbarSettingsCoordinator(
    val viewModel: ToolbarSettingsViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onToggleItem(action: MarkdownAction) = viewModel.toggleItem(action)

    fun onMoveItem(fromIndex: Int, toIndex: Int) = viewModel.moveItem(fromIndex, toIndex)

    fun onResetDefaults() = viewModel.resetDefaults()
}

@Composable
fun rememberToolbarSettingsCoordinator(
    viewModel: ToolbarSettingsViewModel = koinViewModel()
): ToolbarSettingsCoordinator {
    return remember(viewModel) {
        ToolbarSettingsCoordinator(
            viewModel = viewModel
        )
    }
}
