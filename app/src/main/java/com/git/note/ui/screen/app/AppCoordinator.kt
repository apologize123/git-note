package com.git.note.ui.screen.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

/**
 * Screen's coordinator which is responsible for handling actions from the UI layer
 * and one-shot actions based on the new UI state
 */
class AppCoordinator(
    val viewModel: AppViewModel
) {
    val screenStateFlow = viewModel.stateFlow


}

@Composable
fun rememberAppCoordinator(
    viewModel: AppViewModel = koinViewModel()
): AppCoordinator {
    return remember(viewModel) {
        AppCoordinator(
            viewModel = viewModel
        )
    }
}