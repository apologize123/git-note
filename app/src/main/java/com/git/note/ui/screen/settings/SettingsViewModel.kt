package com.git.note.ui.screen.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.AppAboutProvider
import com.git.note.data.EditorPreferences
import com.git.note.data.EditorSettings
import com.git.note.data.NoteIndexRepository
import com.git.note.data.NoteRepository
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
    private val noteRepository: NoteRepository,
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
                        autoSaveDelayMs = settings.autoSaveDelayMs,
                        imageDir = settings.imageDir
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

    fun showImageDirDialog() {
        _stateFlow.update {
            it.copy(
                isImageDirDialogVisible = true,
                imageDirInput = it.imageDir,
                imageDirError = null
            )
        }
    }

    fun dismissImageDirDialog() {
        _stateFlow.update { it.copy(isImageDirDialogVisible = false, imageDirError = null) }
    }

    fun updateImageDirInput(input: String) {
        _stateFlow.update { it.copy(imageDirInput = input, imageDirError = null) }
    }

    fun confirmImageDir() {
        val state = _stateFlow.value
        val input = state.imageDirInput.trim()
        val validationError = EditorSettings.validateImageDirName(input)
        if (validationError != null) {
            _stateFlow.update { it.copy(imageDirError = validationError) }
            return
        }
        viewModelScope.launch {
            // 避免把已有笔记的文件夹设为图片目录（否则该文件夹会从笔记抽屉隐藏）
            if (input != state.imageDir && noteRepository.hasNotesInDirectory(input)) {
                _stateFlow.update { it.copy(imageDirError = "该目录已包含笔记，请使用其他目录名称") }
                return@launch
            }
            if (!editorPreferences.setImageDir(input)) {
                _stateFlow.update { it.copy(imageDirError = "图片资源目录名称不合法") }
                return@launch
            }
            _stateFlow.update {
                it.copy(
                    isImageDirDialogVisible = false,
                    imageDir = input,
                    imageDirInput = input,
                    imageDirError = null
                )
            }
        }
    }
}
