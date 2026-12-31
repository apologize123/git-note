package com.git.note.ui.screen.font

import androidx.navigation3.runtime.NavKey
import com.git.note.data.EditorFontSizes
import kotlinx.serialization.Serializable

/**
 * 字体大小设置页：调整编辑区字体、预览正文及一~六级标题字号，支持一键恢复默认。
 */
@Serializable
data object FontSettingsDestination : NavKey

data class FontSettingsState(
    val title: String = "字体大小",
    val fontSizes: EditorFontSizes = EditorFontSizes()
)

data class FontSettingsActions(
    val onBack: () -> Unit = {},
    /** 编辑区字体大小 */
    val onEditorFontSizeChange: (Float) -> Unit = {},
    /** 预览正文字体大小 */
    val onPreviewBodyFontSizeChange: (Float) -> Unit = {},
    /** 预览标题字号：第一个参数为标题级别 1~6 */
    val onPreviewHeadingFontSizeChange: (Int, Float) -> Unit = { _, _ -> },
    /** 一键恢复默认字体大小 */
    val onResetFontSizes: () -> Unit = {}
)
