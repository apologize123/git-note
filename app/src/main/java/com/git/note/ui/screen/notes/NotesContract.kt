package com.git.note.ui.screen.notes

import androidx.navigation3.runtime.NavKey
import com.git.note.data.Note
import com.git.note.data.NoteFolder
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

/**
 * 待执行的打开笔记请求（由 ViewModel 根据操作结果发出，UI 层 Actions 执行跳转）
 *
 * @param startInEdit 是否强制以「编辑」模式打开（新建笔记时直接进入编辑）
 */
data class NoteOpenRequest(
    val relativePath: String,
    val startInEdit: Boolean = false
)

/**
 * UI State that represents NotesScreen
 **/
data class NotesState(
    val title: String = "全部笔记",
    val folders: List<NoteFolder> = emptyList(),
    val notes: List<Note> = emptyList(),
    /** 当前选中的文件夹；null 表示「全部笔记」 */
    val selectedFolder: String? = null,
    val isLoading: Boolean = false,
    /** 一次性提示消息（Snackbar） */
    val message: String? = null,
    val folderDialog: FolderDialog? = null,
    /** 待打开的笔记（如新建笔记后直接进入编辑器） */
    val pendingOpen: NoteOpenRequest? = null
)

/**
 * Notes Actions emitted from the UI Layer
 * passed to the coordinator to handle
 **/
data class NotesActions(
    val onOpenSettings: () -> Unit = {},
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
    val onMessageShown: () -> Unit = {}
)
