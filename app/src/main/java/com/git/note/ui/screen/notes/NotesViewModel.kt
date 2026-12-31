package com.git.note.ui.screen.notes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.NoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NotesViewModel(
    savedStateHandle: SavedStateHandle,
    val router: NotesDestination,
    private val noteRepository: NoteRepository
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<NotesState> = MutableStateFlow(NotesState())

    val stateFlow: StateFlow<NotesState> = _stateFlow.asStateFlow()

    init {
        refresh()
    }

    /** 重新读取文件夹和当前文件夹下的笔记列表 */
    fun refresh() {
        val selectedFolder = _stateFlow.value.selectedFolder
        viewModelScope.launch {
            _stateFlow.update { it.copy(isLoading = true) }
            val folders = noteRepository.getFolders()
            val notes = noteRepository.getNotes(selectedFolder)
            _stateFlow.update { it.copy(folders = folders, notes = notes, isLoading = false) }
        }
    }

    fun selectFolder(folder: String?) {
        if (_stateFlow.value.selectedFolder == folder) return
        _stateFlow.update {
            it.copy(
                selectedFolder = folder,
                title = folder ?: NoteRepository.ALL_NOTES_NAME
            )
        }
        refresh()
    }

    fun addNote() {
        val folder = _stateFlow.value.selectedFolder
        viewModelScope.launch {
            noteRepository.createNote(folder)
                .onSuccess { note ->
                    refresh()
                    // 新建后直接进入编辑器（以「编辑」模式打开）
                    _stateFlow.update {
                        it.copy(pendingOpen = NoteOpenRequest(note.relativePath, startInEdit = true))
                    }
                }
                .onFailure { showMessage(it.message ?: "创建笔记失败") }
        }
    }

    /** 待打开请求已由 UI 层处理（跳转完成） */
    fun pendingOpenHandled() {
        _stateFlow.update { it.copy(pendingOpen = null) }
    }

    // ---- 文件夹弹窗 ----

    fun requestCreateFolder() {
        _stateFlow.update { it.copy(folderDialog = FolderDialog.Create()) }
    }

    fun requestRenameFolder(folder: String) {
        _stateFlow.update { it.copy(folderDialog = FolderDialog.Rename(target = folder, name = folder)) }
    }

    fun requestDeleteFolder(folder: String) {
        _stateFlow.update { it.copy(folderDialog = FolderDialog.Delete(target = folder)) }
    }

    fun updateDialogInput(input: String) {
        _stateFlow.update { state ->
            val dialog = when (val current = state.folderDialog) {
                is FolderDialog.Create -> current.copy(name = input)
                is FolderDialog.Rename -> current.copy(name = input)
                else -> return@update state
            }
            state.copy(folderDialog = dialog)
        }
    }

    fun dismissDialog() {
        _stateFlow.update { it.copy(folderDialog = null) }
    }

    fun confirmDialog() {
        when (val dialog = _stateFlow.value.folderDialog) {
            null -> Unit
            is FolderDialog.Create -> submitCreateFolder(dialog.name)
            is FolderDialog.Rename -> submitRenameFolder(dialog.target, dialog.name)
            is FolderDialog.Delete -> submitDeleteFolder(dialog.target)
        }
    }

    private fun submitCreateFolder(name: String) {
        viewModelScope.launch {
            noteRepository.createFolder(name)
                .onSuccess {
                    _stateFlow.update { it.copy(folderDialog = null) }
                    refresh()
                }
                .onFailure { showMessage(it.message ?: "创建文件夹失败") }
        }
    }

    private fun submitRenameFolder(oldName: String, newName: String) {
        viewModelScope.launch {
            noteRepository.renameFolder(oldName, newName)
                .onSuccess { renamed ->
                    _stateFlow.update { state ->
                        val selected = if (state.selectedFolder == oldName) renamed.name else state.selectedFolder
                        state.copy(
                            folderDialog = null,
                            selectedFolder = selected,
                            title = selected ?: NoteRepository.ALL_NOTES_NAME
                        )
                    }
                    refresh()
                }
                .onFailure { showMessage(it.message ?: "重命名失败") }
        }
    }

    private fun submitDeleteFolder(folder: String) {
        viewModelScope.launch {
            noteRepository.deleteFolder(folder)
                .onSuccess {
                    _stateFlow.update { state ->
                        val selected = if (state.selectedFolder == folder) null else state.selectedFolder
                        state.copy(
                            folderDialog = null,
                            selectedFolder = selected,
                            title = selected ?: NoteRepository.ALL_NOTES_NAME
                        )
                    }
                    refresh()
                }
                .onFailure { showMessage(it.message ?: "删除失败") }
        }
    }

    private fun showMessage(message: String) {
        _stateFlow.update { it.copy(message = message) }
    }

    fun messageShown() {
        _stateFlow.update { it.copy(message = null) }
    }
}
