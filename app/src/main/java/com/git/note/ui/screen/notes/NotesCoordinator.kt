package com.git.note.ui.screen.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

/**
 * Screen's coordinator which is responsible for handling actions from the UI layer
 * and one-shot actions based on the new UI state
 */
class NotesCoordinator(
    val viewModel: NotesViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onSelectFolder(folder: String?) = viewModel.selectFolder(folder)

    fun onAddNote() = viewModel.addNote()

    fun onPendingOpenHandled() = viewModel.pendingOpenHandled()

    fun onRefresh() = viewModel.refresh()

    fun onSyncClick() = viewModel.onSyncClick()

    fun onSyncNavHandled() = viewModel.pendingSyncNavHandled()

    fun onRequestCreateFolder() = viewModel.requestCreateFolder()

    fun onRequestRenameFolder(folder: String) = viewModel.requestRenameFolder(folder)

    fun onRequestDeleteFolder(folder: String) = viewModel.requestDeleteFolder(folder)

    fun onDialogInputChange(input: String) = viewModel.updateDialogInput(input)

    fun onConfirmDialog() = viewModel.confirmDialog()

    fun onDismissDialog() = viewModel.dismissDialog()

    fun onMessageShown() = viewModel.messageShown()
}

@Composable
fun rememberNotesCoordinator(
    viewModel: NotesViewModel = koinViewModel()
): NotesCoordinator {
    return remember(viewModel) {
        NotesCoordinator(
            viewModel = viewModel
        )
    }
}
