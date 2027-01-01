package com.git.note.ui.screen.notes

import androidx.navigation3.runtime.NavKey
import com.git.note.data.Note
import com.git.note.data.NoteFolder
import com.git.note.data.git.GitSyncStatus
import kotlinx.serialization.Serializable

/**
 * Object used for a type safe destination to a Notes route
 */
@Serializable
data object NotesDestination : NavKey

/**
 * 文件夹相关的弹窗状态
 */
sealed interface FolderDialog {
    /** 新建文件夹 */
    data class Create(val name: String = "") : FolderDialog

    /** 重命名文件夹 */
    data class Rename(val target: String, val name: String) : FolderDialog

    /** 删除文件夹确认 */
    data class Delete(val target: String) : FolderDialog
}

/** 笔记长按菜单触发的弹窗状态 */
sealed interface NoteDialog {
    /** 重命名笔记（同时更新文件名与正文标题） */
    data class Rename(
        val relativePath: String,
        val currentTitle: String,
        val name: String = currentTitle
    ) : NoteDialog

    /** 移动笔记到其他文件夹或根目录 */
    data class Move(
        val relativePath: String,
        val title: String,
        val currentFolder: String?,
        val targetFolder: String? = currentFolder
    ) : NoteDialog

    /** 删除笔记确认 */
    data class Delete(
        val relativePath: String,
        val title: String
    ) : NoteDialog
}

/**
 * 待执行的打开笔记请求（由 ViewModel 根据操作结果发出，UI 层 Actions 执行跳转）
 *
 * @param startInEdit 是否强制以「编辑」模式打开（新建笔记时直接进入编辑）
 */
data class NoteOpenRequest(
    val relativePath: String,
    val startInEdit: Boolean = false
)

/** 顶栏同步按钮触发的导航目标 */
enum class SyncNavTarget { GIT_SETTINGS, GIT_CONFLICT }

/**
 * UI State that represents NotesScreen
 **/
data class NotesState(
    val title: String = "全部笔记",
    val folders: List<NoteFolder> = emptyList(),
    /** 全部笔记数量（用于抽屉「全部笔记」展示） */
    val allNotesCount: Int = 0,
    val notes: List<Note> = emptyList(),
    /** 当前选中的文件夹；null 表示「全部笔记」 */
    val selectedFolder: String? = null,
    val isLoading: Boolean = false,
    /** 一次性提示消息（Snackbar） */
    val message: String? = null,
    val folderDialog: FolderDialog? = null,
    /** 笔记长按菜单触发的弹窗（重命名 / 移动 / 删除） */
    val noteDialog: NoteDialog? = null,
    /** 待打开的笔记（如新建笔记后直接进入编辑器） */
    val pendingOpen: NoteOpenRequest? = null,
    /** Git 同步状态（用于顶栏同步按钮的多状态展示） */
    val gitStatus: GitSyncStatus = GitSyncStatus(),
    /** 顶栏同步按钮触发的待处理跳转（配置页 / 冲突页） */
    val pendingSyncNav: SyncNavTarget? = null,
    /** 列表滚动到顶部的信号：新建笔记或切换文件夹时递增，确保最新记录处于可视区域 */
    val scrollToTopToken: Int = 0
)

/**
 * Notes Actions emitted from the UI Layer
 * passed to the coordinator to handle
 **/
data class NotesActions(
    val onOpenSettings: () -> Unit = {},
    /** 打开全部笔记搜索页 */
    val onOpenSearch: () -> Unit = {},
    /** 顶栏同步按钮：一键同步 / 跳转 Git 配置 / 跳转冲突解决 */
    val onSyncClick: () -> Unit = {},
    val onSyncNavHandled: () -> Unit = {},
    val onOpenGitSettings: () -> Unit = {},
    val onOpenGitConflict: () -> Unit = {},
    val onOpenNotes: () -> Unit = {},
    /** 选择文件夹；null 表示「全部笔记」 */
    val onSelectFolder: (String?) -> Unit = {},
    /** 新建一篇 Markdown 笔记 */
    val onAddNote: () -> Unit = {},
    /** 打开某篇笔记的编辑器 */
    val onOpenNote: (String) -> Unit = {},
    /** 执行 ViewModel 发出的待打开请求（如新建笔记后直接进入编辑器） */
    val onOpenPendingNote: (NoteOpenRequest) -> Unit = {},
    val onPendingOpenHandled: () -> Unit = {},
    val onRequestCreateFolder: () -> Unit = {},
    val onRequestRenameFolder: (String) -> Unit = {},
    val onRequestDeleteFolder: (String) -> Unit = {},
    val onDialogInputChange: (String) -> Unit = {},
    val onConfirmDialog: () -> Unit = {},
    val onDismissDialog: () -> Unit = {},
    /** 切换笔记置顶状态 */
    val onTogglePinNote: (String) -> Unit = {},
    /** 请求重命名笔记 */
    val onRequestRenameNote: (String, String) -> Unit = { _, _ -> },
    /** 请求移动笔记（路径、标题、当前文件夹） */
    val onRequestMoveNote: (String, String, String?) -> Unit = { _, _, _ -> },
    /** 请求删除笔记 */
    val onRequestDeleteNote: (String, String) -> Unit = { _, _ -> },
    /** 修改笔记重命名输入 */
    val onNoteDialogInputChange: (String) -> Unit = {},
    /** 修改移动目标文件夹（null 表示根目录） */
    val onNoteDialogTargetFolderChange: (String?) -> Unit = {},
    val onConfirmNoteDialog: () -> Unit = {},
    val onDismissNoteDialog: () -> Unit = {},
    val onMessageShown: () -> Unit = {}
)
