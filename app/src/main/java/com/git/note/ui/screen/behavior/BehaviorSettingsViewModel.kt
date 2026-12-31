package com.git.note.ui.screen.behavior

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.EditorPreferences
import com.git.note.data.sync.SyncSchedulePreferences
import com.git.note.data.sync.SyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BehaviorSettingsViewModel(
    savedStateHandle: SavedStateHandle,
    val router: BehaviorSettingsDestination,
    private val editorPreferences: EditorPreferences,
    private val syncSchedulePreferences: SyncSchedulePreferences,
    private val syncScheduler: SyncScheduler
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<BehaviorSettingsState> =
        MutableStateFlow(BehaviorSettingsState())

    val stateFlow: StateFlow<BehaviorSettingsState> = _stateFlow.asStateFlow()

    init {
        viewModelScope.launch {
            editorPreferences.settings.collect { settings ->
                _stateFlow.update {
                    it.copy(
                        autoSaveEnabled = settings.autoSaveEnabled,
                        autoSaveDelayMs = settings.autoSaveDelayMs
                    )
                }
            }
        }
        viewModelScope.launch {
            syncSchedulePreferences.settings.collect { schedule ->
                _stateFlow.update { it.copy(syncSchedule = schedule) }
            }
        }
    }

    fun setAutoSaveEnabled(enabled: Boolean) = editorPreferences.setAutoSaveEnabled(enabled)

    fun setAutoSaveDelayMs(delayMs: Long) = editorPreferences.setAutoSaveDelayMs(delayMs)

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
}
