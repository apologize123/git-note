package com.git.note.ui.screen.notes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.NoteIndexRepository
import com.git.note.data.NotePinPreferences
import com.git.note.data.NoteRepository
import com.git.note.data.git.GitSyncManager
import com.git.note.data.git.GitSyncPhase
import com.git.note.data.git.NoteChangeNotifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NotesViewModel(
    savedStateHandle: SavedStateHandle,
    val router: NotesDestination,
    private val noteRepository: NoteRepository,
    private val noteIndexRepository: NoteIndexRepository,
    private val notePinPreferences: NotePinPreferences,
    noteChangeNotifier: NoteChangeNotifier,
    private val gitSyncManager: GitSyncManager
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<NotesState> = MutableStateFlow(NotesState())

    val stateFlow: StateFlow<NotesState> = _stateFlow.asStateFlow()

    init {
        refresh()
        // Git 同步/合并/采用远端等操作改动笔记文件后，自动刷新列表
        noteChangeNotifier.changes
            .onEach { refresh() }
            .launchIn(viewModelScope)
        // 顶栏同步按钮实时反映 Git 状态：未配置 / 未同步 / 已同步 / 同步中 / 冲突 / 等待选择 / 失败
        gitSyncManager.statusFlow
            .onEach { status -> _stateFlow.update { it.copy(gitStatus = status) } }
            .launchIn(viewModelScope)
        viewModelScope.launch { gitSyncManager.refreshStatus() }
    }

    /**
     * 顶栏同步按钮点击：
     * - 未配置 → 打开 Git 配置页；
     * - 有冲突 → 直接进入冲突解决页；
     * - 历史无关等待选择 → 打开 Git 配置页选择采用远端 / 以本地为准；
     * - 同步中 → 忽略；
     * - 其他（未同步 / 已同步 / 上次失败）→ 一键同步。
     */
    fun onSyncClick() {
        val status = _stateFlow.value.gitStatus
        when (status.phase) {
            GitSyncPhase.NOT_CONFIGURED ->
                _stateFlow.update { it.copy(pendingSyncNav = SyncNavTarget.GIT_SETTINGS) }
            GitSyncPhase.CONFLICT ->
                _stateFlow.update { it.copy(pendingSyncNav = SyncNavTarget.GIT_CONFLICT) }
            GitSyncPhase.UNRELATED_HISTORIES ->
                _stateFlow.update { it.copy(pendingSyncNav = SyncNavTarget.GIT_SETTINGS) }
            GitSyncPhase.SYNCING -> Unit
            else -> syncNow()
        }
    }

    private fun syncNow() {
        viewModelScope.launch {
            val result = gitSyncManager.sync()
            val status = gitSyncManager.statusFlow.value
            val message = result.fold(
                onSuccess = {
                    when (status.phase) {
                        GitSyncPhase.CONFLICT -> "有 ${status.conflictCount} 个冲突待解决"
                        GitSyncPhase.UNRELATED_HISTORIES -> GitSyncManager.UNRELATED_MESSAGE
                        else -> status.lastMessage ?: "同步完成"
                    }
                },
                onFailure = { status.error ?: it.message ?: "同步失败" }
            )
            _stateFlow.update { state ->
                state.copy(
                    message = message,
                    pendingSyncNav = when (status.phase) {
                        GitSyncPhase.CONFLICT -> SyncNavTarget.GIT_CONFLICT
                        GitSyncPhase.UNRELATED_HISTORIES -> SyncNavTarget.GIT_SETTINGS
                        else -> state.pendingSyncNav
                    }
                )
            }
        }
    }

    fun pendingSyncNavHandled() {
        _stateFlow.update { it.copy(pendingSyncNav = null) }
    }

    /** 返回笔记列表时清理离开期间残留的一次性提示，避免旧的“同步完成”等提示再次弹出。 */
    fun clearStaleMessageOnResume() {
        if (_stateFlow.value.message != null) {
            _stateFlow.update { it.copy(message = null) }
        }
    }

    /** 重新读取文件夹和当前文件夹下的笔记列表 */
    fun refresh() {
        val selectedFolder = _stateFlow.value.selectedFolder
        viewModelScope.launch {
            _stateFlow.update { it.copy(isLoading = true) }
            val folders = noteRepository.getFolders()
            val notes = noteRepository.getNotes(selectedFolder)
            val allNotesCount = noteRepository.countAllNotes()
            _stateFlow.update {
                it.copy(
                    folders = folders,
                    notes = notes,
                    allNotesCount = allNotesCount,
                    isLoading = false
                )
            }
            try {
                // 同步磁盘最新内容到搜索索引（覆盖 Git 同步、外部修改等）
                noteIndexRepository.syncFromDisk()
            } catch (_: Exception) {
                // 索引可重建，失败不影响列表展示
            }
            // 笔记文件可能已变化（新建/编辑/重命名/删除），重新计算 Git 是否有未提交修改
            gitSyncManager.refreshStatus()
        }
    }

    fun selectFolder(folder: String?) {
        if (_stateFlow.value.selectedFolder == folder) return
        _stateFlow.update {
            it.copy(
                selectedFolder = folder,
                title = folder ?: NoteRepository.ALL_NOTES_NAME,
                scrollToTopToken = it.scrollToTopToken + 1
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
                    // 新建后直接进入编辑器（以「编辑」模式打开），并请求列表回到顶部
                    // 保证返回列表时新笔记位于可视区域内
                    _stateFlow.update {
                        it.copy(
                            pendingOpen = NoteOpenRequest(note.relativePath, startInEdit = true),
                            scrollToTopToken = it.scrollToTopToken + 1
                        )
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

    // ---- 笔记长按操作：置顶 / 重命名 / 移动 / 删除 ----

    fun togglePinNote(relativePath: String) {
        val pinned = notePinPreferences.toggle(relativePath)
        showMessage(if (pinned) "已置顶" else "已取消置顶")
        refresh()
    }

    fun requestRenameNote(relativePath: String, title: String) {
        _stateFlow.update {
            it.copy(noteDialog = NoteDialog.Rename(relativePath = relativePath, currentTitle = title, name = title))
        }
    }

    fun requestMoveNote(relativePath: String, title: String, currentFolder: String?) {
        _stateFlow.update {
            it.copy(
                noteDialog = NoteDialog.Move(
                    relativePath = relativePath,
                    title = title,
                    currentFolder = currentFolder,
                    targetFolder = currentFolder
                )
            )
        }
    }

    fun requestDeleteNote(relativePath: String, title: String) {
        _stateFlow.update {
            it.copy(noteDialog = NoteDialog.Delete(relativePath = relativePath, title = title))
        }
    }

    fun updateNoteDialogInput(input: String) {
        _stateFlow.update { state ->
            val dialog = state.noteDialog
            if (dialog is NoteDialog.Rename) {
                state.copy(noteDialog = dialog.copy(name = input))
            } else {
                state
            }
        }
    }

    fun updateMoveTargetFolder(folder: String?) {
        _stateFlow.update { state ->
            val dialog = state.noteDialog
            if (dialog is NoteDialog.Move) {
                state.copy(noteDialog = dialog.copy(targetFolder = folder))
            } else {
                state
            }
        }
    }

    fun dismissNoteDialog() {
        _stateFlow.update { it.copy(noteDialog = null) }
    }

    fun confirmNoteDialog() {
        when (val dialog = _stateFlow.value.noteDialog) {
            null -> Unit
            is NoteDialog.Rename -> submitRenameNote(dialog)
            is NoteDialog.Move -> submitMoveNote(dialog)
            is NoteDialog.Delete -> submitDeleteNote(dialog)
        }
    }

    private fun submitRenameNote(dialog: NoteDialog.Rename) {
        viewModelScope.launch {
            noteRepository.renameNote(dialog.relativePath, dialog.name)
                .onSuccess {
                    _stateFlow.update { it.copy(noteDialog = null) }
                    showMessage("已重命名笔记")
                    refresh()
                }
                .onFailure { showMessage(it.message ?: "重命名笔记失败") }
        }
    }

    private fun submitMoveNote(dialog: NoteDialog.Move) {
        viewModelScope.launch {
            noteRepository.moveNote(dialog.relativePath, dialog.targetFolder)
                .onSuccess {
                    _stateFlow.update { it.copy(noteDialog = null) }
                    showMessage(if (dialog.targetFolder == null) "已移动到根目录" else "已移动到「${dialog.targetFolder}」")
                    refresh()
                }
                .onFailure { showMessage(it.message ?: "移动笔记失败") }
        }
    }

    private fun submitDeleteNote(dialog: NoteDialog.Delete) {
        viewModelScope.launch {
            noteRepository.deleteNote(dialog.relativePath)
                .onSuccess {
                    _stateFlow.update { it.copy(noteDialog = null) }
                    showMessage("已删除笔记「${dialog.title}」")
                    refresh()
                }
                .onFailure { showMessage(it.message ?: "删除笔记失败") }
        }
    }

    private fun showMessage(message: String) {
        _stateFlow.update { it.copy(message = message) }
    }

    fun messageShown() {
        _stateFlow.update { it.copy(message = null) }
    }
}
