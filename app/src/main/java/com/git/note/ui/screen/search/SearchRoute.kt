package com.git.note.ui.screen.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.git.note.navigation.AppNavigator
import com.git.note.ui.screen.editor.EditorDestination
import org.koin.compose.koinInject

@Composable
fun SearchRoute(
    coordinator: SearchCoordinator = rememberSearchCoordinator()
) {
    val uiState by coordinator.screenStateFlow.collectAsStateWithLifecycle(SearchState())
    val actions = rememberSearchActions(coordinator)
    SearchScreen(uiState, actions)
}

@Composable
fun rememberSearchActions(coordinator: SearchCoordinator): SearchActions {
    val navigator = koinInject<AppNavigator>()
    return remember(coordinator, navigator) {
        SearchActions(
            onBack = { navigator.navigateBack() },
            onQueryChange = coordinator::onQueryChange,
            onOpenResult = { relativePath, keyword ->
                navigator.navigateTo(
                    EditorDestination(
                        relativePath = relativePath,
                        startInEdit = true,
                        highlightKeyword = keyword
                    )
                )
            }
        )
    }
}
