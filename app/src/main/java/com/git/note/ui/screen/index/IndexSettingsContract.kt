package com.git.note.ui.screen.index

import androidx.navigation3.runtime.NavKey
import com.git.note.data.AutoRebuildTiming
import com.git.note.data.IndexStatus
import com.git.note.data.SearchIndexSettings
import kotlinx.serialization.Serializable

/** 全文索引设置页：状态查看、自动重建时机配置、手动重建。 */
@Serializable
data object IndexSettingsDestination : NavKey

data class IndexSettingsState(
    val title: String = "全文索引",
    val settings: SearchIndexSettings = SearchIndexSettings(),
    val status: IndexStatus = IndexStatus(),
    val isConfirmDialogVisible: Boolean = false,
    val message: String? = null
)

data class IndexSettingsActions(
    val onBack: () -> Unit = {},
    val onAutoRebuildEnabledChange: (Boolean) -> Unit = {},
    val onAutoRebuildTimingChange: (AutoRebuildTiming) -> Unit = {},
    val onRequestRebuild: () -> Unit = {},
    val onDismissRebuildConfirm: () -> Unit = {},
    val onConfirmRebuild: () -> Unit = {},
    val onMessageShown: () -> Unit = {}
)
