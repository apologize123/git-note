package com.git.note.ui.screen.toolbar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.EditorPreferences
import com.git.note.ui.screen.editor.components.MarkdownAction
import com.git.note.ui.screen.editor.components.resolveToolbarOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ToolbarSettingsViewModel(
    savedStateHandle: SavedStateHandle,
    val router: ToolbarSettingsDestination,
    private val editorPreferences: EditorPreferences
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<ToolbarSettingsState> = MutableStateFlow(ToolbarSettingsState())

    val stateFlow: StateFlow<ToolbarSettingsState> = _stateFlow.asStateFlow()

    init {
        viewModelScope.launch {
            editorPreferences.settings.collect { settings ->
                val items = resolveToolbarOrder(settings.toolbarOrder).map { action ->
                    ToolbarItemSetting(
                        action = action,
                        visible = action.name !in settings.hiddenToolbarActions
                    )
                }
                val isDefault = items == MarkdownAction.entries.map { ToolbarItemSetting(it, true) }
                _stateFlow.update { it.copy(items = items, isDefault = isDefault) }
            }
        }
    }

    fun resetDefaults() = editorPreferences.resetToolbarConfig()

    fun toggleItem(action: MarkdownAction) {
        val settings = editorPreferences.settings.value
        val hidden = settings.hiddenToolbarActions.toMutableSet()
        if (!hidden.remove(action.name)) {
            hidden.add(action.name)
        }
        val order = resolveToolbarOrder(settings.toolbarOrder).map { it.name }
        editorPreferences.setToolbarConfig(order, hidden)
    }

    fun moveItem(fromIndex: Int, toIndex: Int) {
        val settings = editorPreferences.settings.value
        val order = resolveToolbarOrder(settings.toolbarOrder).toMutableList()
        if (fromIndex !in order.indices || toIndex !in order.indices || fromIndex == toIndex) return
        val moved = order.removeAt(fromIndex)
        order.add(toIndex, moved)
        editorPreferences.setToolbarConfig(order.map { it.name }, settings.hiddenToolbarActions)
    }
}
