package com.git.note.ui.screen.editor

import android.net.Uri
import androidx.compose.ui.text.input.TextFieldValue
import androidx.navigation3.runtime.NavKey
import com.git.note.data.EditorFontSizes
import com.git.note.ui.screen.editor.components.MarkdownAction
import kotlinx.serialization.Serializable

/**
 * 打开某篇笔记的编辑器。
 *
 * @param relativePath 笔记相对 notes 根目录的路径，如 "工作/周报.md"
 * @param startInEdit 是否强制以「编辑」模式打开（新建笔记时直接进入编辑模式，不覆盖已保存的模式偏好）
 */
@Serializable
data class EditorDestination(
    val relativePath: String,
    val startInEdit: Boolean = false,
    /** 从搜索结果打开时传入的关键字：进入编辑器后高亮全部出现位置并滚动到第一处 */
    val highlightKeyword: String? = null,
    /** 是否禁止按内容标题自动重命名文件（解决 Git 冲突时编辑原路径文件） */
    val preserveFileName: Boolean = false
) : NavKey

/** 编辑器显示模式 */
enum class EditorMode(val label: String) {
    /** 仅编辑 */
    EDIT("编辑"),

    /** 所见所得：左侧编辑，右侧实时预览 */
    SPLIT("所见所得"),

    /** 仅预览 */
    PREVIEW("预览")
}

data class EditorState(
    val relativePath: String = "",
    val title: String = "",
    val textFieldValue: TextFieldValue = TextFieldValue(),
    val mode: EditorMode = EditorMode.EDIT,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isDirty: Boolean = false,
    val message: String? = null,
    /** 工具栏实际显示的操作（由设置页配置的顺序与显示内容决定） */
    val toolbarActions: List<MarkdownAction> = MarkdownAction.entries,
    /** 编辑器与预览字体大小（来自设置页） */
    val fontSizes: EditorFontSizes = EditorFontSizes(),
    /** 搜索打开笔记时传入的高亮关键字；为空表示不高亮 */
    val highlightKeyword: String? = null
)

data class EditorActions(
    /** 返回上一页（会先保存未保存的内容） */
    val onBack: () -> Unit = {},
    val onTextChange: (TextFieldValue) -> Unit = {},
    /** 右上角模式按钮：按 编辑 → 所见所得 → 预览 循环切换 */
    val onCycleMode: () -> Unit = {},
    val onToolbarAction: (MarkdownAction) -> Unit = {},
    /** 从系统图片选择器选好图片后回调（用于复制到私有目录并插入 Markdown 引用） */
    val onImagePicked: (Uri) -> Unit = {},
    /** 插入网络图片：在光标处写入 `![描述](url)` */
    val onInsertImageLink: (url: String, description: String) -> Unit = { _, _ -> },
    /** 立即保存（如页面进入后台时） */
    val onSaveNow: () -> Unit = {},
    /** 预览中点击任务列表复选框，切换对应行（0 起始行号）的完成状态 */
    val onToggleTask: (Int) -> Unit = {},
    val onMessageShown: () -> Unit = {}
)
