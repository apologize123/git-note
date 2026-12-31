package com.git.note.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 笔记仓库：以 Markdown 文件保存笔记，全部存放在 app 私有目录（filesDir/notes）下。
 *
 * 目录结构：
 * ```
 * filesDir/notes/
 * ├── 未命名笔记.md          // 未归入文件夹的笔记
 * ├── 工作/                  // 文件夹 = 子目录
 * │   └── 周报.md
 * └── 生活/
 *     └── 购物清单.md
 * ```
 */
class NoteRepository(private val rootDir: File) {

    private val notesRoot: File
        get() = rootDir.also { it.mkdirs() }

    /** 所有文件夹，按名称排序。 */
    suspend fun getFolders(): List<NoteFolder> = withContext(Dispatchers.IO) {
        notesRoot.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?.map { NoteFolder(it.name) }
            .orEmpty()
    }

    /**
     * 读取笔记列表，按最后修改时间倒序。
     *
     * @param folder 文件夹名；为 null 表示「全部笔记」（递归读取所有 .md 文件）
     */
    suspend fun getNotes(folder: String?): List<Note> = withContext(Dispatchers.IO) {
        val files = if (folder == null) {
            notesRoot.walkTopDown()
                .filter { it.isFile && it.isMarkdown() && !it.name.startsWith(".") }
                .toList()
        } else {
            File(notesRoot, folder)
                .takeIf { it.isDirectory }
                ?.listFiles()
                ?.filter { it.isFile && it.isMarkdown() && !it.name.startsWith(".") }
                .orEmpty()
        }
        files.sortedByDescending { it.lastModified() }.map { it.toNote() }
    }

    /** 创建文件夹，名称不合法或已存在时返回失败。 */
    suspend fun createFolder(name: String): Result<NoteFolder> = withContext(Dispatchers.IO) {
        runCatching {
            val folderName = validateFolderName(name)
            val dir = File(notesRoot, folderName)
            check(!dir.exists()) { "文件夹「$folderName」已存在" }
            check(dir.mkdirs()) { "创建文件夹失败" }
            NoteFolder(folderName)
        }
    }

    /** 重命名文件夹，名称不合法、已存在或原文件夹不存在时返回失败。 */
    suspend fun renameFolder(oldName: String, newName: String): Result<NoteFolder> = withContext(Dispatchers.IO) {
        runCatching {
            val targetName = validateFolderName(newName)
            val dir = File(notesRoot, oldName)
            check(dir.isDirectory) { "文件夹「$oldName」不存在" }
            check(targetName != oldName) { "新名称与原名称相同" }
            val target = File(notesRoot, targetName)
            check(!target.exists()) { "文件夹「$targetName」已存在" }
            check(dir.renameTo(target)) { "重命名失败" }
            NoteFolder(targetName)
        }
    }

    /** 删除文件夹及其中的全部笔记。 */
    suspend fun deleteFolder(name: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(notesRoot, name)
            check(dir.isDirectory) { "文件夹「$name」不存在" }
            check(dir.deleteRecursively()) { "删除文件夹失败" }
        }
    }

    /**
     * 新建一篇 Markdown 笔记。
     *
     * @param folder 目标文件夹名；为 null 时创建在 notes 根目录
     */
    suspend fun createNote(folder: String?): Result<Note> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = if (folder == null) {
                notesRoot
            } else {
                File(notesRoot, folder).also { check(it.isDirectory) { "文件夹「$folder」不存在" } }
            }
            val title = generateUniqueTitle(dir)
            val file = File(dir, "$title.md")
            check(file.createNewFile()) { "创建笔记失败" }
            file.writeText("# $title\n\n")
            file.toNote()
        }
    }

    private fun validateFolderName(name: String): String {
        val folderName = name.trim()
        check(folderName.isNotEmpty()) { "文件夹名称不能为空" }
        check(folderName != ALL_NOTES_NAME) { "「$ALL_NOTES_NAME」为保留名称" }
        check(folderName.length <= MAX_FOLDER_NAME_LENGTH) { "文件夹名称不能超过 $MAX_FOLDER_NAME_LENGTH 个字符" }
        check(!folderName.startsWith(".")) { "名称不能以 . 开头" }
        check(folderName.none { it in ILLEGAL_NAME_CHARS }) { "名称不能包含 \\ / : * ? \" < > |" }
        return folderName
    }

    private fun generateUniqueTitle(dir: File): String {
        if (!File(dir, "$DEFAULT_NOTE_TITLE.md").exists()) return DEFAULT_NOTE_TITLE
        var index = 2
        while (File(dir, "$DEFAULT_NOTE_TITLE $index.md").exists()) {
            index++
        }
        return "$DEFAULT_NOTE_TITLE $index"
    }

    private fun File.isMarkdown(): Boolean = extension.equals("md", ignoreCase = true)

    private fun File.toNote(): Note {
        val parentName = parentFile?.takeIf { it.absolutePath != notesRoot.absolutePath }?.name
        return Note(
            title = nameWithoutExtension,
            folder = parentName,
            lastModified = lastModified(),
            relativePath = relativeTo(notesRoot).path
        )
    }

    companion object {
        const val ALL_NOTES_NAME = "全部笔记"
        const val DEFAULT_NOTE_TITLE = "未命名笔记"
        private const val MAX_FOLDER_NAME_LENGTH = 50
        private const val ILLEGAL_NAME_CHARS = "\\/:*?\"<>|"
    }
}
