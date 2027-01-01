package com.git.note.ui.screen.git.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.git.GitPreferences
import com.git.note.data.git.GitSyncManager
import com.git.note.data.git.GitSyncPhase
import com.git.note.data.sync.SyncSchedulePreferences
import com.git.note.data.sync.SyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GitSettingsViewModel(
    savedStateHandle: SavedStateHandle,
    val router: GitSettingsDestination,
    private val syncManager: GitSyncManager,
    private val gitPreferences: GitPreferences,
    private val syncSchedulePreferences: SyncSchedulePreferences,
    private val syncScheduler: SyncScheduler
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<GitSettingsState> = MutableStateFlow(
        GitSettingsState(status = syncManager.statusFlow.value)
    )
    val stateFlow: StateFlow<GitSettingsState> = _stateFlow.asStateFlow()

    init {
        if (router.requestDisconnect && gitPreferences.current() != null) {
            _stateFlow.update { it.copy(dialog = GitSettingsDialog.Disconnect) }
        }
        syncManager.statusFlow
            .onEach { status ->
                _stateFlow.update { state ->
                    state.copy(status = status, busy = state.busy && status.phase == GitSyncPhase.SYNCING)
                }
            }
            .launchIn(viewModelScope)
        viewModelScope.launch { syncManager.refreshStatus() }
        viewModelScope.launch {
            syncSchedulePreferences.settings.collect { schedule ->
                _stateFlow.update { it.copy(syncSchedule = schedule) }
            }
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        syncSchedulePreferences.setEnabled(enabled)
        syncScheduler.apply()
    }

    fun setSyncIntervalMinutes(minutes: Long) {
        syncSchedulePreferences.setIntervalMinutes(minutes)
        syncScheduler.apply()
    }

    fun setWifiOnly(wifiOnly: Boolean) {
        syncSchedulePreferences.setWifiOnly(wifiOnly)
        syncScheduler.apply()
    }

    fun syncNow() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(busy = true, message = null) }
            val result = syncManager.sync()
            _stateFlow.update { it.copy(busy = false) }
            val status = syncManager.statusFlow.value
            val message = result.fold(
                onSuccess = {
                    when (status.phase) {
                        GitSyncPhase.CONFLICT -> "有 ${status.conflictCount} 个冲突待解决"
                        GitSyncPhase.UNRELATED_HISTORIES -> GitSyncManager.UNRELATED_MESSAGE
                        else -> status.lastMessage ?: "同步完成"
                    }
                },
                onFailure = { status.error ?: it.message ?: "同步失败" },
            )
            _stateFlow.update { it.copy(message = message) }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(dialog = null, busy = true) }
            syncManager.disconnect()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    message = "已断开 Git 同步",
                )
            }
        }
    }

    fun adoptRemote() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(dialog = null, busy = true) }
            val result = syncManager.adoptRemote()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    message = result.fold(
                        onSuccess = { "已采用远端版本" },
                        onFailure = { error -> error.message ?: "采用远端版本失败" },
                    ),
                )
            }
        }
    }

    fun adoptLocal() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(dialog = null, busy = true) }
            val result = syncManager.adoptLocal()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    message = result.fold(
                        onSuccess = { "已用本地笔记覆盖远端" },
                        onFailure = { error -> error.message ?: "以本地为准推送失败" },
                    ),
                )
            }
        }
    }

    fun showDialog(dialog: GitSettingsDialog) {
        _stateFlow.update { it.copy(dialog = dialog) }
    }

    fun dismissDialog() {
        _stateFlow.update { it.copy(dialog = null) }
    }

    fun messageShown() {
        _stateFlow.update { it.copy(message = null) }
    }
}
