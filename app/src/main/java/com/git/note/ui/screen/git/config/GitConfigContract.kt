package com.git.note.ui.screen.git.config

import androidx.navigation3.runtime.NavKey
import com.git.note.data.git.DEFAULT_COMMIT_MESSAGE
import com.git.note.data.git.GitAuthType
import com.git.note.data.git.GitSyncStatus
import com.git.note.data.git.GitTlsTrust
import kotlinx.serialization.Serializable

@Serializable
data object GitConfigDestination : NavKey

/** 连接/编辑 Git 远程仓库的表单。 */
data class GitConfigForm(
    val remoteUrl: String = "",
    /** true 使用 HTTP（明文），false 使用 HTTPS */
    val useHttp: Boolean = false,
    val authType: GitAuthType = GitAuthType.TOKEN,
    val username: String = "",
    val authorName: String = "",
    val commitMessage: String = DEFAULT_COMMIT_MESSAGE,
    /** HTTPS 自签证书（PEM，可选） */
    val customCertificate: String = "",
    val secret: String = "",
    val branch: String = "",
    val autoSyncOnSave: Boolean = true,
)

sealed interface GitConfigDialog {
    /** 已有仓库切换分支：确认后会移除 .git 并重新初始化（笔记文件保留） */
    data class BranchSwitch(
        val fromBranch: String,
        val toBranch: String,
        val autoSyncOnSave: Boolean = true
    ) : GitConfigDialog
}

/** 保存成功后的去向 */
enum class GitConfigExit {
    /** 仅保存（未开启保存后自动同步）：返回上一页 */
    BACK,
    /** 保存并同步：用 Git 同步页替换当前连接配置页，展示同步结果/待选择状态 */
    SYNC_STATUS,
    /** 保存并首次同步后产生冲突：用冲突解决页替换当前连接配置页 */
    CONFLICT,
}

data class GitConfigState(
    val title: String = "Git 连接配置",
    val status: GitSyncStatus = GitSyncStatus(),
    val form: GitConfigForm = GitConfigForm(),
    val testing: Boolean = false,
    val testSuccess: Boolean = false,
    /** 密码 / PAT 是否明文显示（仅界面状态，不持久化） */
    val secretVisible: Boolean = false,
    val branches: List<String> = emptyList(),
    val testMessage: String? = null,
    val error: String? = null,
    val busy: Boolean = false,
    val dialog: GitConfigDialog? = null,
    val message: String? = null,
    /** 保存成功后的去向，由 Route 消费 */
    val exit: GitConfigExit? = null,
) {
    /** 未写协议时按「使用 HTTP」开关补全协议头 */
    val effectiveRemoteUrl: String
        get() {
            val trimmed = form.remoteUrl.trim()
            return when {
                trimmed.isEmpty() -> ""
                trimmed.startsWith("https://") || trimmed.startsWith("http://") -> trimmed
                form.useHttp -> "http://$trimmed"
                else -> "https://$trimmed"
            }
        }

    val certificateError: String?
        get() = runCatching {
            GitTlsTrust.normalize(form.customCertificate)
        }.exceptionOrNull()?.message

    val canTest: Boolean
        get() = effectiveRemoteUrl.isNotBlank() &&
            credentialsReady &&
            certificateError == null &&
            !testing && !busy && !testSuccess

    /** 当前输入是否具备测试/保存凭据：新输入或（编辑已有配置且认证方式相同）可复用已保存密钥 */
    val credentialsReady: Boolean
        get() = when (form.authType) {
            GitAuthType.BASIC -> form.username.isNotBlank() && (form.secret.isNotBlank() || canReuseSavedSecret)
            GitAuthType.TOKEN -> form.secret.isNotBlank() || canReuseSavedSecret
        }

    val canReuseSavedSecret: Boolean
        get() = status.configured && status.hasSecret && status.authType == form.authType

    val canSave: Boolean
        get() = testSuccess && form.branch.isNotBlank() && credentialsReady &&
            certificateError == null && !busy

    /** 测试按钮不可用时的原因提示（测试中、已通过或忙碌时不提示） */
    val testBlockedReason: String?
        get() = when {
            busy || testing || testSuccess -> null
            effectiveRemoteUrl.isBlank() -> "请先填写仓库地址"
            certificateError != null -> certificateError
            form.authType == GitAuthType.BASIC && form.username.isBlank() -> "请输入用户名"
            !credentialsReady -> if (form.authType == GitAuthType.BASIC) "请输入密码" else "请输入访问令牌"
            else -> null
        }

    /** 保存按钮不可用时的原因提示（已保存/忙碌时不提示） */
    val saveBlockedReason: String?
        get() = when {
            busy -> null
            effectiveRemoteUrl.isBlank() -> "请填写仓库地址"
            certificateError != null -> certificateError
            !testSuccess -> "请先测试连接"
            form.branch.isBlank() -> "请选择目标分支"
            !credentialsReady -> if (form.authType == GitAuthType.BASIC) "请输入密码" else "请输入访问令牌"
            else -> null
        }
}

data class GitConfigActions(
    val onBack: () -> Unit = {},
    val onUrlChange: (String) -> Unit = {},
    val onUseHttpChange: (Boolean) -> Unit = {},
    val onAuthTypeChange: (GitAuthType) -> Unit = {},
    val onUsernameChange: (String) -> Unit = {},
    val onAuthorNameChange: (String) -> Unit = {},
    val onCommitMessageChange: (String) -> Unit = {},
    val onCertificateChange: (String) -> Unit = {},
    val onSecretChange: (String) -> Unit = {},
    val onToggleSecretVisibility: () -> Unit = {},
    val onBranchSelect: (String) -> Unit = {},
    val onAutoSyncChange: (Boolean) -> Unit = {},
    val onTestConnection: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onBranchSwitchConfirm: () -> Unit = {},
    val onDialogDismiss: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
    val onExitHandled: () -> Unit = {},
    val onOpenConflictsReplacingSelf: () -> Unit = {},
    val onOpenSyncReplacingSelf: () -> Unit = {},
)
