package com.git.note.data

/**
 * 编辑器与预览的字体大小配置（单位 sp）。
 *
 * @param editorSp 编辑区（Markdown 源码输入）字体大小
 * @param previewBodySp 预览正文（段落、列表、引用等）字体大小
 * @param previewH1Sp ~ [previewH6Sp] 预览中一~六级标题字号
 */
data class EditorFontSizes(
    val editorSp: Float = DEFAULT_EDITOR_SP,
    val previewBodySp: Float = DEFAULT_PREVIEW_BODY_SP,
    val previewH1Sp: Float = DEFAULT_PREVIEW_H1_SP,
    val previewH2Sp: Float = DEFAULT_PREVIEW_H2_SP,
    val previewH3Sp: Float = DEFAULT_PREVIEW_H3_SP,
    val previewH4Sp: Float = DEFAULT_PREVIEW_H4_SP,
    val previewH5Sp: Float = DEFAULT_PREVIEW_H5_SP,
    val previewH6Sp: Float = DEFAULT_PREVIEW_H6_SP
) {
    /** 预览正文行高 */
    val previewBodyLineHeightSp: Float get() = previewBodySp * 1.45f

    /** 取第 [level] 级预览标题字号（1~6） */
    fun headingSp(level: Int): Float = when (level) {
        1 -> previewH1Sp
        2 -> previewH2Sp
        3 -> previewH3Sp
        4 -> previewH4Sp
        5 -> previewH5Sp
        else -> previewH6Sp
    }

    /** 预览区：各级标题按 [level] 更新 */
    fun withHeading(level: Int, sp: Float): EditorFontSizes {
        val value = sp.coerceIn(MIN_PREVIEW_HEADING_SP, MAX_PREVIEW_HEADING_SP)
        return when (level) {
            1 -> copy(previewH1Sp = value)
            2 -> copy(previewH2Sp = value)
            3 -> copy(previewH3Sp = value)
            4 -> copy(previewH4Sp = value)
            5 -> copy(previewH5Sp = value)
            else -> copy(previewH6Sp = value)
        }
    }

    companion object {
        const val DEFAULT_EDITOR_SP = 15f
        const val DEFAULT_PREVIEW_BODY_SP = 15f

        /** 默认值对齐 Material 3 Typography（displayLarge ~ titleLarge） */
        const val DEFAULT_PREVIEW_H1_SP = 57f
        const val DEFAULT_PREVIEW_H2_SP = 45f
        const val DEFAULT_PREVIEW_H3_SP = 36f
        const val DEFAULT_PREVIEW_H4_SP = 28f
        const val DEFAULT_PREVIEW_H5_SP = 24f
        const val DEFAULT_PREVIEW_H6_SP = 22f

        const val MIN_EDITOR_SP = 10f
        const val MAX_EDITOR_SP = 32f
        const val MIN_PREVIEW_BODY_SP = 10f
        const val MAX_PREVIEW_BODY_SP = 32f
        const val MIN_PREVIEW_HEADING_SP = 12f
        const val MAX_PREVIEW_HEADING_SP = 64f
    }
}

/**
 * 编辑器相关偏好设置（由设置页修改，编辑器页面读取生效）。
 *
 * @param toolbarOrder 工具栏操作名称的顺序（MarkdownAction.name）；为空表示默认顺序
 * @param hiddenToolbarActions 被隐藏的工具栏操作名称
 * @param fontSizes 编辑器与预览的字体大小
 */
data class EditorSettings(
    val toolbarOrder: List<String> = emptyList(),
    val hiddenToolbarActions: Set<String> = emptySet(),
    val fontSizes: EditorFontSizes = EditorFontSizes(),
    /** 是否在输入停顿后自动保存（关闭后仍会在返回/切后台时保存） */
    val autoSaveEnabled: Boolean = true,
    /** 自动保存延迟（毫秒） */
    val autoSaveDelayMs: Long = DEFAULT_AUTO_SAVE_DELAY_MS,
    /** 图片资源目录名称（位于笔记根目录下，仅影响之后新插入的图片） */
    val imageDir: String = DEFAULT_IMAGE_DIR
) {
    companion object {
        const val DEFAULT_AUTO_SAVE_DELAY_MS = 700L
        val AUTO_SAVE_DELAY_OPTIONS_MS = listOf(500L, 700L, 1000L, 2000L, 5000L)

        const val DEFAULT_IMAGE_DIR = NoteImageStore.MEDIA_DIR
        const val MAX_IMAGE_DIR_LENGTH = 30
        private const val ILLEGAL_IMAGE_DIR_CHARS = "\\/:*?\"<>|"

        /** 校验图片资源目录名称，合法返回 null，否则返回错误文案。 */
        fun validateImageDirName(input: String): String? {
            val name = input.trim()
            return when {
                name.isEmpty() -> "目录名称不能为空"
                name.length > MAX_IMAGE_DIR_LENGTH -> "目录名称不能超过 $MAX_IMAGE_DIR_LENGTH 个字符"
                name.startsWith(".") -> "目录名称不能以 . 开头"
                name.any { it in ILLEGAL_IMAGE_DIR_CHARS } -> "目录名称不能包含 \\ / : * ? \" < > |"
                name.equals(NoteRepository.ALL_NOTES_NAME, ignoreCase = true) -> "「${NoteRepository.ALL_NOTES_NAME}」为保留名称"
                else -> null
            }
        }

        fun isValidImageDirName(input: String): Boolean = validateImageDirName(input) == null
    }
}
