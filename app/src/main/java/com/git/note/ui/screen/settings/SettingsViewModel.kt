package com.git.note.ui.screen.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.AppAboutProvider
import com.git.note.data.EditorPreferences
import com.git.note.data.NoteIndexRepository
import com.git.note.data.SearchIndexPreferences
import com.git.note.data.git.GitSyncManager
import com.git.note.ui.screen.editor.components.MarkdownAction
import com.git.note.ui.screen.editor.components.resolveToolbarOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    savedStateHandle: SavedStateHandle,
    val router: SettingsDestination,
    private val editorPreferences: EditorPreferences,
    private val searchIndexPreferences: SearchIndexPreferences,
    private val noteIndexRepository: NoteIndexRepository,
    private val appAboutProvider: AppAboutProvider,
    private val gitSyncManager: GitSyncManager
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<SettingsState> = MutableStateFlow(
        SettingsState(aboutInfo = appAboutProvider.load())
    )

    val stateFlow: StateFlow<SettingsState> = _stateFlow.asStateFlow()

    init {
        viewModelScope.launch {
            editorPreferences.settings.collect { settings ->
                val visibleCount = resolveToolbarOrder(settings.toolbarOrder)
                    .count { it.name !in settings.hiddenToolbarActions }
                _stateFlow.update { state ->
                    state.copy(
                        visibleToolbarCount = visibleCount,
                        totalToolbarCount = MarkdownAction.entries.size,
                        fontSizes = settings.fontSizes,
                        autoSaveEnabled = settings.autoSaveEnabled,
                        autoSaveDelayMs = settings.autoSaveDelayMs
                    )
                }
            }
        }
        viewModelScope.launch {
            searchIndexPreferences.settings.collect { settings ->
                _stateFlow.update { it.copy(indexSettings = settings) }
            }
        }
        viewModelScope.launch {
            noteIndexRepository.statusFlow.collect { status ->
                _stateFlow.update { it.copy(indexStatus = status) }
            }
        }
        viewModelScope.launch { noteIndexRepository.refreshStatus() }
        gitSyncManager.statusFlow
            .onEach { status -> _stateFlow.update { it.copy(gitStatus = status) } }
            .launchIn(viewModelScope)
        viewModelScope.launch { gitSyncManager.refreshStatus() }
    }

    fun showAbout() {
        _stateFlow.update { it.copy(isAboutDialogVisible = true) }
    }

    fun dismissAbout() {
        _stateFlow.update { it.copy(isAboutDialogVisible = false) }
    }

    fun showAutoSaveDialog() {
        _stateFlow.update { it.copy(isAutoSaveDialogVisible = true) }
    }

    fun dismissAutoSaveDialog() {
        _stateFlow.update { it.copy(isAutoSaveDialogVisible = false) }
    }

    fun setAutoSaveEnabled(enabled: Boolean) = editorPreferences.setAutoSaveEnabled(enabled)

    fun setAutoSaveDelayMs(delayMs: Long) = editorPreferences.setAutoSaveDelayMs(delayMs)
}
