package com.git.note.ui.screen.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsViewModel(
    savedStateHandle: SavedStateHandle,
    val router: SettingsDestination
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<SettingsState> = MutableStateFlow(SettingsState())

    val stateFlow: StateFlow<SettingsState> = _stateFlow.asStateFlow()


}
