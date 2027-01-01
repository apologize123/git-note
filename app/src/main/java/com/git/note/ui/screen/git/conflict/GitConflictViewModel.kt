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

    private val initialStatus = syncManager.statusFlow.value

    private val _stateFlow = MutableStateFlow(
        GitConflictState(
            conflicts = initialStatus.conflicts,
            loading = true,
            mergeInProgress = initialStatus.mergeInProgress,
            canCompleteMerge = initialStatus.canCompleteMerge,
            totalConflicts = if (initialStatus.mergeInProgress) initialStatus.conflicts.size else 0
        )
    )
    val stateFlow: StateFlow<GitConflictState> = _stateFlow.asStateFlow()

    init {
        syncManager.statusFlow
            .onEach { status ->
                _stateFlow.update { state ->
                    val conflicts = status.conflicts
                    val total = when {
                        conflicts.isNotEmpty() -> maxOf(
                            if (status.mergeInProgress) state.totalConflicts else 0,
                            conflicts.size
                        )
                        status.mergeInProgress -> state.totalConflicts
                        else -> 0
                    }
                    state.copy(
                        conflicts = conflicts,
                        loading = false,
                        mergeInProgress = status.mergeInProgress,
                        canCompleteMerge = status.canCompleteMerge,
                        totalConflicts = total
                    )
                }
            }
            .launchIn(viewModelScope)
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            syncManager.refreshStatus()
            _stateFlow.update { it.copy(loading = false) }
        }
    }

    /** 点击「保留本地 / 使用远端」只弹出确认，不立即覆盖文件。 */
    fun requestResolve(path: String, keepLocal: Boolean) {
        val conflict = _stateFlow.value.conflicts.firstOrNull { it.path == path } ?: return
        _stateFlow.update {
            it.copy(
                pendingSide = PendingConflictSide(
                    path = path,
                    keepLocal = keepLocal,
                    kind = conflict.kind
                )
            )
        }
    }

    fun confirmSide() {
        val pending = _stateFlow.value.pendingSide ?: return
        _stateFlow.update { it.copy(pendingSide = null) }
        resolve(pending.path, pending.keepLocal)
    }

    fun dismissSide() {
        _stateFlow.update { it.copy(pendingSide = null) }
    }

    private fun resolve(path: String, keepLocal: Boolean) {
        runAction(
            path = path,
            onSuccess = if (keepLocal) "已保留本地版本：$path" else "已使用远端版本：$path",
            action = { syncManager.resolve(path, keepLocal) }
        )
    }

    fun markResolved(path: String) {
        runAction(
            path = path,
            onSuccess = "已标记为已解决：$path",
            action = { syncManager.markResolved(path) }
        )
    }

    fun completeMerge() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(busy = true, isCompleting = true) }
            val result = syncManager.completeMerge()
            val status = syncManager.statusFlow.value
            _stateFlow.update {
                it.copy(
                    busy = false,
                    isCompleting = false,
                    message = result.fold(
                        onSuccess = { status.lastMessage ?: "合并完成，已推送" },
                        onFailure = { error -> error.message ?: "完成合并失败" }
                    ),
                    exitEvent = if (result.isSuccess) GitConflictExitEvent.COMPLETED else it.exitEvent
                )
            }
        }
    }

    fun abortMerge() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(busy = true, isAborting = true, showAbortDialog = false) }
            val result = syncManager.abortMerge()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    isAborting = false,
                    message = result.fold(
                        onSuccess = { "已放弃合并，恢复到合并前状态" },
                        onFailure = { error -> error.message ?: "放弃合并失败" }
                    ),
                    exitEvent = if (result.isSuccess) GitConflictExitEvent.ABORTED else it.exitEvent
                )
            }
        }
    }

    fun showAbortDialog() = _stateFlow.update { it.copy(showAbortDialog = true) }
    fun dismissAbortDialog() = _stateFlow.update { it.copy(showAbortDialog = false) }
    fun messageShown() = _stateFlow.update { it.copy(message = null) }
    fun exitEventHandled() = _stateFlow.update { it.copy(exitEvent = null) }

    private fun runAction(
        path: String,
        onSuccess: String,
        action: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _stateFlow.update { it.copy(busy = true, activeConflictPath = path) }
            val result = action()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    activeConflictPath = null,
                    message = result.fold(
                        onSuccess = { onSuccess },
                        onFailure = { error -> error.message ?: "操作失败" }
                    )
                )
            }
        }
    }
}
