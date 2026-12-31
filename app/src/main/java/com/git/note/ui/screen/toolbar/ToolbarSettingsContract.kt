package com.git.note.ui.screen.toolbar

import androidx.navigation3.runtime.NavKey
import com.git.note.ui.screen.editor.components.MarkdownAction
import kotlinx.serialization.Serializable

/**
 * 工具栏设置页：配置编辑页快捷工具栏的显示内容与顺序（支持拖动排序）。
 */
@Serializable
data object ToolbarSettingsDestination : NavKey

/** 工具栏中单个操作的配置项（列表顺序即工具栏顺序） */
data class ToolbarItemSetting(
    val action: MarkdownAction,
    val visible: Boolean
)

data class ToolbarSettingsState(
    val title: String = "工具栏",
    val items: List<ToolbarItemSetting> = emptyList(),
    /** 当前是否已是默认配置（默认顺序、全部显示），用于控制「恢复默认」按钮可用状态 */
    val isDefault: Boolean = true
)

data class ToolbarSettingsActions(
    val onBack: () -> Unit = {},
    /** 切换某个操作在工具栏中显示/隐藏 */
    val onToggleItem: (MarkdownAction) -> Unit = {},
    /** 拖动排序：将 [fromIndex] 位置的项移动到 [toIndex] 位置 */
    val onMoveItem: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    /** 一键恢复默认工具栏配置（默认顺序、全部显示） */
    val onResetDefaults: () -> Unit = {}
)
