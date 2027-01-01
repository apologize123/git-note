package com.git.note.ui.screen.git.conflict

import androidx.navigation3.runtime.NavKey
import com.git.note.data.git.GitConflictItem
import kotlinx.serialization.Serializable

@Serializable
data object GitConflictDestination : NavKey

data class GitConflictState(
    val title: String = "解决冲突",
    val conflicts: List<GitConflictItem> = emptyList(),
    val mergeInProgress: Boolean = false,
    val canCompleteMerge: Boolean = false,
    val busy: Boolean = false,
    val showAbortDialog: Boolean = false,
    val message: String? = null,
)

data class GitConflictActions(
    val onBack: () -> Unit = {},
    val onKeepLocal: (String) -> Unit = {},
    val onKeepRemote: (String) -> Unit = {},
    val onOpenInEditor: (String) -> Unit = {},
    val onMarkResolved: (String) -> Unit = {},
    val onCompleteMerge: () -> Unit = {},
    val onAbortRequest: () -> Unit = {},
    val onAbortConfirm: () -> Unit = {},
    val onAbortDismiss: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)
