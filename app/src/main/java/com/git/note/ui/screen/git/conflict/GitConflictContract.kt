package com.git.note.ui.screen.git.conflict

import androidx.navigation3.runtime.NavKey
import com.git.note.data.git.GitConflictItem
import com.git.note.data.git.GitConflictKind
import kotlinx.serialization.Serializable

@Serializable
data object GitConflictDestination : NavKey

/** 等待确认的整文件选边操作 */
data class PendingConflictSide(
    val path: String,
    val keepLocal: Boolean,
    val kind: GitConflictKind
)

/** 冲突页处理完成后通知导航层返回上一页 */
enum class GitConflictExitEvent {
    COMPLETED,
    ABORTED
}

data class GitConflictState(
    val title: String = "解决冲突",
    val conflicts: List<GitConflictItem> = emptyList(),
    /** 首次进入时正在从仓库读取冲突列表（避免先闪一下空状态导致缺少冲突卡片与编辑入口） */
    val loading: Boolean = true,
    val mergeInProgress: Boolean = false,
    val canCompleteMerge: Boolean = false,
    val busy: Boolean = false,
    /** 当前正在处理的冲突文件路径（用于单卡片加载反馈） */
    val activeConflictPath: String? = null,
    /** 本次冲突会话最初出现的冲突总数（用于展示处理进度） */
    val totalConflicts: Int = 0,
    val isCompleting: Boolean = false,
    val isAborting: Boolean = false,
    val pendingSide: PendingConflictSide? = null,
    val exitEvent: GitConflictExitEvent? = null,
    val showAbortDialog: Boolean = false,
    val message: String? = null,
)

data class GitConflictActions(
    val onBack: () -> Unit = {},
    val onKeepLocal: (String) -> Unit = {},
    val onKeepRemote: (String) -> Unit = {},
    val onConfirmSide: () -> Unit = {},
    val onDismissSide: () -> Unit = {},
    val onOpenInEditor: (String) -> Unit = {},
    val onMarkResolved: (String) -> Unit = {},
    val onCompleteMerge: () -> Unit = {},
    val onAbortRequest: () -> Unit = {},
    val onAbortConfirm: () -> Unit = {},
    val onAbortDismiss: () -> Unit = {},
    val onExitHandled: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)
