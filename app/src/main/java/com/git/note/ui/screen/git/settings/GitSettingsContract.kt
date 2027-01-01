package com.git.note.ui.screen.git.settings

import androidx.navigation3.runtime.NavKey
import com.git.note.data.git.GitSyncStatus
import com.git.note.data.sync.SyncScheduleSettings
import kotlinx.serialization.Serializable

@Serializable
data class GitSettingsDestination(
    /** 进入后直接弹出断开 Git 同步确认弹窗（从设置页「断开 Git」入口进入） */
    val requestDisconnect: Boolean = false,
) : NavKey

sealed interface GitSettingsDialog {
    data object Disconnect : GitSettingsDialog
    data object AdoptRemote : GitSettingsDialog
    data object AdoptLocal : GitSettingsDialog
}

data class GitSettingsState(
    val title: String = "Git 同步",
    val status: GitSyncStatus = GitSyncStatus(),
    val busy: Boolean = false,
    val dialog: GitSettingsDialog? = null,
    val message: String? = null,
    /** 后台定时同步规则（通过右上角设置按钮的 Dialog 配置） */
    val syncSchedule: SyncScheduleSettings = SyncScheduleSettings(),
)

data class GitSettingsActions(
    val onBack: () -> Unit = {},
    val onEditConfig: () -> Unit = {},
    val onSyncNow: () -> Unit = {},
    val onDisconnectRequest: () -> Unit = {},
    val onDisconnectConfirm: () -> Unit = {},
    val onOpenConflicts: () -> Unit = {},
    val onAdoptRemoteRequest: () -> Unit = {},
    val onAdoptRemoteConfirm: () -> Unit = {},
    val onAdoptLocalRequest: () -> Unit = {},
    val onAdoptLocalConfirm: () -> Unit = {},
    val onDialogDismiss: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
    val onBackgroundSyncEnabledChange: (Boolean) -> Unit = {},
    val onSyncIntervalChange: (Long) -> Unit = {},
    val onWifiOnlyChange: (Boolean) -> Unit = {}
)
