package com.git.note.ui.screen.git.conflict

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

class GitConflictCoordinator(
    val viewModel: GitConflictViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onKeepLocal(path: String) = viewModel.requestResolve(path, keepLocal = true)
    fun onKeepRemote(path: String) = viewModel.requestResolve(path, keepLocal = false)
    fun onConfirmSide() = viewModel.confirmSide()
    fun onDismissSide() = viewModel.dismissSide()
    fun onMarkResolved(path: String) = viewModel.markResolved(path)
    fun onCompleteMerge() = viewModel.completeMerge()
    fun onAbortRequest() = viewModel.showAbortDialog()
    fun onAbortConfirm() = viewModel.abortMerge()
    fun onAbortDismiss() = viewModel.dismissAbortDialog()
    fun onExitEventHandled() = viewModel.exitEventHandled()
    fun onMessageShown() = viewModel.messageShown()
    fun onRefresh() = viewModel.refresh()
}

@Composable
fun rememberGitConflictCoordinator(
    viewModel: GitConflictViewModel = koinViewModel()
): GitConflictCoordinator {
    return remember(viewModel) {
        GitConflictCoordinator(viewModel = viewModel)
    }
}
