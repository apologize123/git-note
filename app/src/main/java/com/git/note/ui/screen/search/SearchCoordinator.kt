package com.git.note.ui.screen.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

class SearchCoordinator(
    val viewModel: SearchViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onQueryChange(query: String) = viewModel.onQueryChange(query)
}

@Composable
fun rememberSearchCoordinator(
    viewModel: SearchViewModel = koinViewModel()
): SearchCoordinator {
    return remember(viewModel) {
        SearchCoordinator(viewModel = viewModel)
    }
}
