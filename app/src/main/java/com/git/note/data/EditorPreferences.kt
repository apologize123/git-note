package com.git.note.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 编辑器偏好设置（SharedPreferences）：
 * - 上次使用的编辑模式（编辑 / 所见所得 / 预览）；
 * - 设置页可配置项：工具栏显示内容与顺序、编辑器/预览字体大小。
 */
class EditorPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())

    /** 当前设置（可观察，设置页修改后编辑器即时生效） */
    val settings: StateFlow<EditorSettings> = _settings.asStateFlow()

    fun getEditorMode(): String? = prefs.getString(KEY_EDITOR_MODE, null)

    fun setEditorMode(mode: String) {
        prefs.edit { putString(KEY_EDITOR_MODE, mode) }
    }

    // ---- 工具栏配置 ----

    fun setToolbarConfig(order: List<String>, hidden: Set<String>) {
        update { it.copy(toolbarOrder = order, hiddenToolbarActions = hidden) }
    }

    /** 一键恢复默认工具栏配置：默认顺序、全部显示 */
    fun resetToolbarConfig() {
        update { it.copy(toolbarOrder = emptyList(), hiddenToolbarActions = emptySet()) }
    }

    // ---- 字体大小 ----

    fun setEditorFontSize(sp: Float) {
        update {
            it.copy(
                fontSizes = it.fontSizes.copy(
                    editorSp = sp.coerceIn(
                        EditorFontSizes.MIN_EDITOR_SP,
                        EditorFontSizes.MAX_EDITOR_SP
                    )
                )
            )
        }
    }

    fun setPreviewBodyFontSize(sp: Float) {
        update {
            it.copy(
                fontSizes = it.fontSizes.copy(
                    previewBodySp = sp.coerceIn(
                        EditorFontSizes.MIN_PREVIEW_BODY_SP,
                        EditorFontSizes.MAX_PREVIEW_BODY_SP
                    )
                )
            )
        }
    }

    /** 设置预览中第 [level] 级标题（1~6）的字号 */
    fun setPreviewHeadingFontSize(level: Int, sp: Float) {
        update { it.copy(fontSizes = it.fontSizes.withHeading(level, sp)) }
    }

    /** 一键恢复默认的编辑器与预览字体大小 */
    fun resetFontSizes() {
        update { it.copy(fontSizes = EditorFontSizes()) }
    }

    // ---- 自动保存 ----

    fun setAutoSaveEnabled(enabled: Boolean) {
        update { it.copy(autoSaveEnabled = enabled) }
    }

    fun setAutoSaveDelayMs(delayMs: Long) {
        val normalized = delayMs.takeIf { it in EditorSettings.AUTO_SAVE_DELAY_OPTIONS_MS }
            ?: EditorSettings.DEFAULT_AUTO_SAVE_DELAY_MS
        update { it.copy(autoSaveDelayMs = normalized) }
    }

    // ---- 图片资源目录 ----

    /** 设置图片资源目录名称（相对笔记根目录）；名称不合法时返回 false。 */
    fun setImageDir(dirName: String): Boolean {
        val normalized = dirName.trim()
        if (!EditorSettings.isValidImageDirName(normalized)) return false
        update { it.copy(imageDir = normalized) }
        return true
    }

    fun resetImageDir() {
        update { it.copy(imageDir = EditorSettings.DEFAULT_IMAGE_DIR) }
    }

    // ---- 内部实现 ----

    private inline fun update(transform: (EditorSettings) -> EditorSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        val fonts = updated.fontSizes
        prefs.edit {
            putString(KEY_TOOLBAR_ORDER, updated.toolbarOrder.joinToString(SEPARATOR))
            putString(KEY_HIDDEN_ACTIONS, updated.hiddenToolbarActions.joinToString(SEPARATOR))
            putFloat(KEY_EDITOR_FONT_SIZE, fonts.editorSp)
            putFloat(KEY_PREVIEW_BODY_FONT_SIZE, fonts.previewBodySp)
            putFloat(KEY_PREVIEW_H1_FONT_SIZE, fonts.previewH1Sp)
            putFloat(KEY_PREVIEW_H2_FONT_SIZE, fonts.previewH2Sp)
            putFloat(KEY_PREVIEW_H3_FONT_SIZE, fonts.previewH3Sp)
            putFloat(KEY_PREVIEW_H4_FONT_SIZE, fonts.previewH4Sp)
            putFloat(KEY_PREVIEW_H5_FONT_SIZE, fonts.previewH5Sp)
            putFloat(KEY_PREVIEW_H6_FONT_SIZE, fonts.previewH6Sp)
            putBoolean(KEY_AUTO_SAVE_ENABLED, updated.autoSaveEnabled)
            putLong(KEY_AUTO_SAVE_DELAY_MS, updated.autoSaveDelayMs)
            putString(KEY_IMAGE_DIR, updated.imageDir)
        }
    }

    private fun loadSettings(): EditorSettings {
        val order = prefs.getString(KEY_TOOLBAR_ORDER, null)
            ?.split(SEPARATOR)
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val hidden = prefs.getString(KEY_HIDDEN_ACTIONS, null)
            ?.split(SEPARATOR)
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty()
        val fonts = EditorFontSizes(
            editorSp = prefs.getFloat(KEY_EDITOR_FONT_SIZE, EditorFontSizes.DEFAULT_EDITOR_SP)
                .coerceIn(EditorFontSizes.MIN_EDITOR_SP, EditorFontSizes.MAX_EDITOR_SP),
            previewBodySp = prefs.getFloat(KEY_PREVIEW_BODY_FONT_SIZE, EditorFontSizes.DEFAULT_PREVIEW_BODY_SP)
                .coerceIn(EditorFontSizes.MIN_PREVIEW_BODY_SP, EditorFontSizes.MAX_PREVIEW_BODY_SP),
            previewH1Sp = prefs.getFloat(KEY_PREVIEW_H1_FONT_SIZE, EditorFontSizes.DEFAULT_PREVIEW_H1_SP)
                .coerceIn(EditorFontSizes.MIN_PREVIEW_HEADING_SP, EditorFontSizes.MAX_PREVIEW_HEADING_SP),
            previewH2Sp = prefs.getFloat(KEY_PREVIEW_H2_FONT_SIZE, EditorFontSizes.DEFAULT_PREVIEW_H2_SP)
                .coerceIn(EditorFontSizes.MIN_PREVIEW_HEADING_SP, EditorFontSizes.MAX_PREVIEW_HEADING_SP),
            previewH3Sp = prefs.getFloat(KEY_PREVIEW_H3_FONT_SIZE, EditorFontSizes.DEFAULT_PREVIEW_H3_SP)
                .coerceIn(EditorFontSizes.MIN_PREVIEW_HEADING_SP, EditorFontSizes.MAX_PREVIEW_HEADING_SP),
            previewH4Sp = prefs.getFloat(KEY_PREVIEW_H4_FONT_SIZE, EditorFontSizes.DEFAULT_PREVIEW_H4_SP)
                .coerceIn(EditorFontSizes.MIN_PREVIEW_HEADING_SP, EditorFontSizes.MAX_PREVIEW_HEADING_SP),
            previewH5Sp = prefs.getFloat(KEY_PREVIEW_H5_FONT_SIZE, EditorFontSizes.DEFAULT_PREVIEW_H5_SP)
                .coerceIn(EditorFontSizes.MIN_PREVIEW_HEADING_SP, EditorFontSizes.MAX_PREVIEW_HEADING_SP),
            previewH6Sp = prefs.getFloat(KEY_PREVIEW_H6_FONT_SIZE, EditorFontSizes.DEFAULT_PREVIEW_H6_SP)
                .coerceIn(EditorFontSizes.MIN_PREVIEW_HEADING_SP, EditorFontSizes.MAX_PREVIEW_HEADING_SP)
        )
        val autoSaveDelayMs = prefs.getLong(KEY_AUTO_SAVE_DELAY_MS, EditorSettings.DEFAULT_AUTO_SAVE_DELAY_MS)
            .takeIf { it in EditorSettings.AUTO_SAVE_DELAY_OPTIONS_MS }
            ?: EditorSettings.DEFAULT_AUTO_SAVE_DELAY_MS
        val imageDir = prefs.getString(KEY_IMAGE_DIR, EditorSettings.DEFAULT_IMAGE_DIR)
            ?.trim()
            ?.takeIf { EditorSettings.isValidImageDirName(it) }
            ?: EditorSettings.DEFAULT_IMAGE_DIR
        return EditorSettings(
            toolbarOrder = order,
            hiddenToolbarActions = hidden,
            fontSizes = fonts,
            autoSaveEnabled = prefs.getBoolean(KEY_AUTO_SAVE_ENABLED, true),
            autoSaveDelayMs = autoSaveDelayMs,
            imageDir = imageDir
        )
    }

    private companion object {
        const val PREFS_NAME = "editor_preferences"
        const val KEY_EDITOR_MODE = "editor_mode"
        const val KEY_TOOLBAR_ORDER = "toolbar_order"
        const val KEY_HIDDEN_ACTIONS = "toolbar_hidden_actions"
        const val KEY_EDITOR_FONT_SIZE = "editor_font_size_sp"
        const val KEY_PREVIEW_BODY_FONT_SIZE = "preview_body_font_size_sp"
        const val KEY_PREVIEW_H1_FONT_SIZE = "preview_h1_font_size_sp"
        const val KEY_PREVIEW_H2_FONT_SIZE = "preview_h2_font_size_sp"
        const val KEY_PREVIEW_H3_FONT_SIZE = "preview_h3_font_size_sp"
        const val KEY_PREVIEW_H4_FONT_SIZE = "preview_h4_font_size_sp"
        const val KEY_PREVIEW_H5_FONT_SIZE = "preview_h5_font_size_sp"
        const val KEY_PREVIEW_H6_FONT_SIZE = "preview_h6_font_size_sp"
        const val KEY_AUTO_SAVE_ENABLED = "auto_save_enabled"
        const val KEY_AUTO_SAVE_DELAY_MS = "auto_save_delay_ms"
        const val KEY_IMAGE_DIR = "image_dir"
        const val SEPARATOR = ","
    }
}
