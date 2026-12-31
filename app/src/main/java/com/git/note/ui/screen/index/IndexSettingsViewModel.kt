package com.git.note.ui.screen.index

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.AutoRebuildTiming
import com.git.note.data.NoteIndexRepository
import com.git.note.data.SearchIndexPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class IndexSettingsViewModel(
    savedStateHandle: SavedStateHandle,
    val router: IndexSettingsDestination,
    private val searchIndexPreferences: SearchIndexPreferences,
    private val noteIndexRepository: NoteIndexRepository
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<IndexSettingsState> =
        MutableStateFlow(IndexSettingsState(settings = searchIndexPreferences.settings.value))

    val stateFlow: StateFlow<IndexSettingsState> = _stateFlow.asStateFlow()

    init {
        viewModelScope.launch {
            searchIndexPreferences.settings.collect { settings ->
                _stateFlow.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            noteIndexRepository.statusFlow.collect { status ->
                _stateFlow.update { it.copy(status = status) }
            }
        }
        viewModelScope.launch { noteIndexRepository.refreshStatus() }
    }

    fun setAutoRebuildEnabled(enabled: Boolean) =
        searchIndexPreferences.setAutoRebuildEnabled(enabled)

    fun setAutoRebuildTiming(timing: AutoRebuildTiming) =
        searchIndexPreferences.setAutoRebuildTiming(timing)

    fun requestRebuild() {
        if (_stateFlow.value.status.isRebuilding) return
        _stateFlow.update { it.copy(isConfirmDialogVisible = true) }
    }

    fun dismissRebuildConfirm() {
        _stateFlow.update { it.copy(isConfirmDialogVisible = false) }
    }

    fun confirmRebuild() {
        _stateFlow.update { it.copy(isConfirmDialogVisible = false) }
        viewModelScope.launch {
            val result = noteIndexRepository.rebuildFromDisk()
            val message = result.fold(
                onSuccess = { count -> "已重建 $count 篇笔记索引" },
                onFailure = { error -> "重建失败：${error.message ?: "未知错误"}" }
            )
            _stateFlow.update { it.copy(message = message) }
        }
    }

    fun messageShown() {
        _stateFlow.update { it.copy(message = null) }
    }
}
