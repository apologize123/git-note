package com.git.note.ui.screen.font

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.EditorPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FontSettingsViewModel(
    savedStateHandle: SavedStateHandle,
    val router: FontSettingsDestination,
    private val editorPreferences: EditorPreferences
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<FontSettingsState> = MutableStateFlow(FontSettingsState())

    val stateFlow: StateFlow<FontSettingsState> = _stateFlow.asStateFlow()

    init {
        viewModelScope.launch {
            editorPreferences.settings.collect { settings ->
                _stateFlow.update { it.copy(fontSizes = settings.fontSizes) }
            }
        }
    }

    fun setEditorFontSize(sp: Float) = editorPreferences.setEditorFontSize(sp)

    fun setPreviewBodyFontSize(sp: Float) = editorPreferences.setPreviewBodyFontSize(sp)

    fun setPreviewHeadingFontSize(level: Int, sp: Float) =
        editorPreferences.setPreviewHeadingFontSize(level, sp)

    fun resetFontSizes() = editorPreferences.resetFontSizes()
}
