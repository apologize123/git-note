package com.git.note.ui.screen.settings

import androidx.navigation3.runtime.NavKey
import com.git.note.data.AppAboutInfo
import com.git.note.data.EditorFontSizes
import com.git.note.data.EditorSettings
import com.git.note.data.IndexStatus
import com.git.note.data.SearchIndexSettings
import com.git.note.data.git.GitSyncStatus
import com.git.note.ui.screen.editor.components.MarkdownAction
import kotlinx.serialization.Serializable


/**
 * Object used for a type safe destination to a Settings route
 */
@Serializable
data object SettingsDestination : NavKey

/**
 * UI State that represents SettingsScreen
 **/
data class SettingsState(
    val title: String = "设置",
    /** 工具栏当前显示的按钮数量 */
    val visibleToolbarCount: Int = MarkdownAction.entries.size,
    /** 工具栏全部按钮数量 */
    val totalToolbarCount: Int = MarkdownAction.entries.size,
    /** 字体大小（用于展示摘要） */
    val fontSizes: EditorFontSizes = EditorFontSizes(),
    /** 编辑器自动保存配置（输入停顿后保存当前笔记） */
    val autoSaveEnabled: Boolean = true,
    val autoSaveDelayMs: Long = EditorSettings.DEFAULT_AUTO_SAVE_DELAY_MS,
    /** 是否显示「自动保存」设置弹窗 */
    val isAutoSaveDialogVisible: Boolean = false,
    /** 图片资源目录（相对笔记根目录的文件夹名，仅影响之后新插入的图片） */
    val imageDir: String = EditorSettings.DEFAULT_IMAGE_DIR,
    /** 是否显示「图片资源目录」设置弹窗 */
    val isImageDirDialogVisible: Boolean = false,
    /** 「图片资源目录」弹窗输入值 */
    val imageDirInput: String = EditorSettings.DEFAULT_IMAGE_DIR,
    /** 「图片资源目录」弹窗错误提示（如目录已被笔记占用） */
    val imageDirError: String? = null,
    /** 全文索引状态与配置（用于展示摘要） */
    val indexStatus: IndexStatus = IndexStatus(),
    val indexSettings: SearchIndexSettings = SearchIndexSettings(),
    /** Git 同步状态（用于「Git 同步」入口摘要） */
    val gitStatus: GitSyncStatus = GitSyncStatus(),
    /** 应用信息（来自当前安装包与项目配置，用于「关于」卡片摘要与弹窗） */
    val aboutInfo: AppAboutInfo? = null,
    /** 是否显示「关于」弹窗 */
    val isAboutDialogVisible: Boolean = false
)

/**
 * Settings Actions emitted from the UI Layer
 * passed to the coordinator to handle
 **/
data class SettingsActions(
    val onBack: () -> Unit = {},
    /** 打开工具栏配置页（编辑工具栏内容与顺序） */
    val onOpenToolbarSettings: () -> Unit = {},
    /** 打开字体大小配置页 */
    val onOpenFontSettings: () -> Unit = {},
    /** 打开自动保存设置弹窗 */
    val onShowAutoSaveDialog: () -> Unit = {},
    /** 关闭自动保存设置弹窗 */
    val onDismissAutoSaveDialog: () -> Unit = {},
    /** 切换自动保存开关 */
    val onAutoSaveEnabledChange: (Boolean) -> Unit = {},
    /** 修改自动保存延迟 */
    val onAutoSaveDelayChange: (Long) -> Unit = {},
    /** 打开图片资源目录设置弹窗 */
    val onShowImageDirDialog: () -> Unit = {},
    /** 关闭图片资源目录设置弹窗 */
    val onDismissImageDirDialog: () -> Unit = {},
    /** 修改图片资源目录输入 */
    val onImageDirInputChange: (String) -> Unit = {},
    /** 确认保存图片资源目录 */
    val onConfirmImageDir: () -> Unit = {},
    /** 打开全文索引配置页 */
    val onOpenIndexSettings: () -> Unit = {},
    /** 打开 Git 同步页（查看状态/执行同步） */
    val onOpenGitSettings: () -> Unit = {},
    /** 打开 Git 配置编辑（从「远程仓库」卡片编辑入口进入） */
    val onEditGitConfig: () -> Unit = {},
    /** 请求断开 Git 同步（从「远程仓库」卡片断开入口进入） */
    val onDisconnectGit: () -> Unit = {},
    /** 打开「关于」弹窗 */
    val onShowAbout: () -> Unit = {},
    /** 关闭「关于」弹窗 */
    val onDismissAbout: () -> Unit = {}
)
