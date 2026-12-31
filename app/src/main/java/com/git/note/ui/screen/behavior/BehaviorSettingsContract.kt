package com.git.note.ui.screen.behavior

import androidx.navigation3.runtime.NavKey
import com.git.note.data.sync.SyncScheduleSettings
import kotlinx.serialization.Serializable

/** 自动保存与后台同步设置页。 */
@Serializable
data object BehaviorSettingsDestination : NavKey

data class BehaviorSettingsState(
    val title: String = "保存与同步",
    val autoSaveEnabled: Boolean = true,
    val autoSaveDelayMs: Long = 700L,
    val syncSchedule: SyncScheduleSettings = SyncScheduleSettings()
)

data class BehaviorSettingsActions(
    val onBack: () -> Unit = {},
    val onAutoSaveEnabledChange: (Boolean) -> Unit = {},
    val onAutoSaveDelayChange: (Long) -> Unit = {},
    val onBackgroundSyncEnabledChange: (Boolean) -> Unit = {},
    val onSyncIntervalChange: (Long) -> Unit = {},
    val onWifiOnlyChange: (Boolean) -> Unit = {}
)
