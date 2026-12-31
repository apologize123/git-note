package com.git.note.ui.screen.behavior

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.koin.androidx.compose.koinViewModel

class BehaviorSettingsCoordinator(
    val viewModel: BehaviorSettingsViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onAutoSaveEnabledChange(enabled: Boolean) = viewModel.setAutoSaveEnabled(enabled)

    fun onAutoSaveDelayChange(delayMs: Long) = viewModel.setAutoSaveDelayMs(delayMs)

    fun onBackgroundSyncEnabledChange(enabled: Boolean) = viewModel.setBackgroundSyncEnabled(enabled)

    fun onSyncIntervalChange(minutes: Long) = viewModel.setSyncIntervalMinutes(minutes)

    fun onWifiOnlyChange(wifiOnly: Boolean) = viewModel.setWifiOnly(wifiOnly)
}

@Composable
fun rememberBehaviorSettingsCoordinator(
    viewModel: BehaviorSettingsViewModel = koinViewModel()
): BehaviorSettingsCoordinator {
    return remember(viewModel) {
        BehaviorSettingsCoordinator(viewModel = viewModel)
    }
}
