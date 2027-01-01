package com.git.note.ui.screen.git.conflict

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.git.GitSyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GitConflictViewModel(
    savedStateHandle: SavedStateHandle,
    val router: GitConflictDestination,
    private val syncManager: GitSyncManager
) : ViewModel() {

    private val _stateFlow = MutableStateFlow(GitConflictState())
    val stateFlow: StateFlow<GitConflictState> = _stateFlow.asStateFlow()

    init {
        syncManager.statusFlow
            .onEach { status ->
                _stateFlow.update {
                    it.copy(
                        conflicts = status.conflicts,
                        mergeInProgress = status.mergeInProgress,
                        canCompleteMerge = status.canCompleteMerge
                    )
                }
            }
            .launchIn(viewModelScope)
        viewModelScope.launch { syncManager.refreshStatus() }
    }

    fun resolve(path: String, keepLocal: Boolean) {
        runAction(
            onSuccess = if (keepLocal) "已保留本地版本" else "已使用远端版本",
            action = { syncManager.resolve(path, keepLocal) }
        )
    }

    fun markResolved(path: String) {
        runAction(
            onSuccess = "已标记为已解决：$path",
            action = { syncManager.markResolved(path) }
        )
    }

    fun completeMerge() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(busy = true) }
            val result = syncManager.completeMerge()
            val status = syncManager.statusFlow.value
            _stateFlow.update {
                it.copy(
                    busy = false,
                    message = result.fold(
                        onSuccess = { status.lastMessage ?: "合并完成，已推送" },
                        onFailure = { error -> error.message ?: "完成合并失败" }
                    )
                )
            }
        }
    }

    fun abortMerge() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(busy = true, showAbortDialog = false) }
            val result = syncManager.abortMerge()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    message = result.fold(
                        onSuccess = { "已放弃合并，恢复到合并前状态" },
                        onFailure = { error -> error.message ?: "放弃合并失败" }
                    )
                )
            }
        }
    }

    fun showAbortDialog() = _stateFlow.update { it.copy(showAbortDialog = true) }
    fun dismissAbortDialog() = _stateFlow.update { it.copy(showAbortDialog = false) }
    fun messageShown() = _stateFlow.update { it.copy(message = null) }

    private fun runAction(onSuccess: String, action: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _stateFlow.update { it.copy(busy = true) }
            val result = action()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    message = result.fold(
                        onSuccess = { onSuccess },
                        onFailure = { error -> error.message ?: "操作失败" }
                    )
                )
            }
        }
    }
}
