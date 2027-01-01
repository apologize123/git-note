package com.git.note.ui.screen.git.settings

import androidx.navigation3.runtime.NavKey
import com.git.note.data.git.DEFAULT_COMMIT_MESSAGE
import com.git.note.data.git.GitAuthType
import com.git.note.data.git.GitSyncStatus
import com.git.note.data.sync.SyncScheduleSettings
import kotlinx.serialization.Serializable

@Serializable
data object GitSettingsDestination : NavKey

/** Editable configuration form shown in the Git settings page. */
data class GitConfigForm(
    val remoteUrl: String = "",
    val authType: GitAuthType = GitAuthType.TOKEN,
    val username: String = "",
    val authorName: String = "",
    val commitMessage: String = DEFAULT_COMMIT_MESSAGE,
    val secret: String = "",
    val branch: String = "",
    val autoSyncOnSave: Boolean = true,
)

sealed interface GitSettingsDialog {
    data object Disconnect : GitSettingsDialog
    data object AdoptRemote : GitSettingsDialog
    data object AdoptLocal : GitSettingsDialog
    /** 已有仓库切换分支：确认后会移除 .git 并重新初始化（笔记文件保留） */
    data class BranchSwitch(val fromBranch: String, val toBranch: String) : GitSettingsDialog
}

data class GitSettingsState(
    val title: String = "Git 同步",
    val status: GitSyncStatus = GitSyncStatus(),
    /** 正在编辑配置（未配置时默认进入编辑态） */
    val editing: Boolean = true,
    val form: GitConfigForm = GitConfigForm(),
    val testing: Boolean = false,
    val testSuccess: Boolean = false,
    val branches: List<String> = emptyList(),
    val testMessage: String? = null,
    val error: String? = null,
    val busy: Boolean = false,
    val dialog: GitSettingsDialog? = null,
    val message: String? = null,
    /** 后台定时同步规则（通过右上角设置按钮的 Dialog 配置） */
    val syncSchedule: SyncScheduleSettings = SyncScheduleSettings(),
) {
    val canTest: Boolean get() =
        form.remoteUrl.isNotBlank() && credentialsReady && !testing && !busy && !testSuccess

    /** 当前输入是否具备测试/保存凭据：新输入或（编辑已有配置且认证方式相同）可复用已保存密钥 */
    val credentialsReady: Boolean get() = when (form.authType) {
        GitAuthType.BASIC -> form.username.isNotBlank() && (form.secret.isNotBlank() || canReuseSavedSecret)
        GitAuthType.TOKEN -> form.secret.isNotBlank() || canReuseSavedSecret
    }

    val canReuseSavedSecret: Boolean get() =
        status.configured && status.hasSecret && status.authType == form.authType

    val canSave: Boolean get() = testSuccess && form.branch.isNotBlank() && credentialsReady && !busy
}

data class GitSettingsActions(
    val onBack: () -> Unit = {},
    val onUrlChange: (String) -> Unit = {},
    val onAuthTypeChange: (GitAuthType) -> Unit = {},
    val onUsernameChange: (String) -> Unit = {},
    val onAuthorNameChange: (String) -> Unit = {},
    val onCommitMessageChange: (String) -> Unit = {},
    val onSecretChange: (String) -> Unit = {},
    val onBranchSelect: (String) -> Unit = {},
    val onAutoSyncChange: (Boolean) -> Unit = {},
    val onTestConnection: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onEditConfig: () -> Unit = {},
    val onCancelEdit: () -> Unit = {},
    val onSyncNow: () -> Unit = {},
    val onDisconnectRequest: () -> Unit = {},
    val onDisconnectConfirm: () -> Unit = {},
    val onBranchSwitchConfirm: () -> Unit = {},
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
