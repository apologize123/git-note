package com.git.note.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 笔记列表置顶配置：保存被置顶笔记的相对路径集合（SharedPreferences）。
 *
 * 置顶属于本地展示偏好，不写入 Markdown，也不参与 Git 同步；
 * 笔记重命名、移动、删除或文件夹重命名/删除时由 [NoteRepository] 同步更新路径。
 */
class NotePinPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _pinnedPaths = MutableStateFlow(readPinnedPaths())

    /** 当前被置顶笔记的相对路径集合 */
    val pinnedPaths: StateFlow<Set<String>> = _pinnedPaths.asStateFlow()

    fun isPinned(relativePath: String): Boolean = relativePath in _pinnedPaths.value

    /** 切换置顶状态，返回切换后是否置顶。 */
    fun toggle(relativePath: String): Boolean {
        val currentlyPinned = isPinned(relativePath)
        update { current ->
            if (currentlyPinned) current - relativePath else current + relativePath
        }
        return !currentlyPinned
    }

    /** 当笔记路径变化（重命名 / 移动）时同步置顶记录。 */
    fun renamePath(oldPath: String, newPath: String) {
        if (oldPath == newPath) return
        update { current ->
            if (oldPath !in current) current else (current - oldPath) + newPath
        }
    }

    fun removePath(relativePath: String) {
        update { current -> current - relativePath }
    }

    fun renameFolder(oldFolder: String, newFolder: String) {
        val prefix = "$oldFolder/"
        update { current ->
            current.map { path ->
                if (path.startsWith(prefix)) "$newFolder/${path.removePrefix(prefix)}" else path
            }.toSet()
        }
    }

    fun removeFolder(folder: String) {
        val prefix = "$folder/"
        update { current -> current.filterNot { it.startsWith(prefix) }.toSet() }
    }

    private fun readPinnedPaths(): Set<String> =
        prefs.getStringSet(KEY_PINNED_PATHS, emptySet())?.toSet().orEmpty()

    private fun update(transform: (Set<String>) -> Set<String>) {
        val updated = transform(_pinnedPaths.value)
        _pinnedPaths.value = updated
        prefs.edit().putStringSet(KEY_PINNED_PATHS, updated).apply()
    }

    private companion object {
        const val PREFS_NAME = "note_list_preferences"
        const val KEY_PINNED_PATHS = "pinned_paths"
    }
}
