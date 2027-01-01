package com.git.note.data

import com.git.note.data.git.RepoLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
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
class NoteRepository(
    private val rootDir: File,
    private val repoLock: RepoLock = RepoLock(),
    private val noteIndexRepository: NoteIndexRepository? = null,
    private val editorPreferences: EditorPreferences? = null,
    private val notePinPreferences: NotePinPreferences? = null
) {

    private val notesRoot: File
        get() = rootDir.canonicalFile.also { it.mkdirs() }

    private fun currentImageDir(): String =
        editorPreferences?.settings?.value?.imageDir
            ?.takeIf { EditorSettings.isValidImageDirName(it) }
            ?: NoteImageStore.MEDIA_DIR

    private fun isImageDirectory(name: String): Boolean {
        val configured = currentImageDir()
        return name.equals(NoteImageStore.MEDIA_DIR, ignoreCase = true) ||
            name.equals(configured, ignoreCase = true)
    }

    /** 所有文件夹，按名称排序（图片目录不对用户展示）。 */
    suspend fun getFolders(): List<NoteFolder> = withContext(Dispatchers.IO) {
        notesRoot.listFiles()
            ?.filter {
                it.isDirectory &&
                    !it.name.startsWith(".") &&
                    !isImageDirectory(it.name)
            }
            ?.sortedBy { it.name.lowercase() }
            ?.map { dir ->
                val count = dir.listFiles()
                    ?.count { it.isFile && it.isMarkdown() && !it.name.startsWith(".") }
                    ?: 0
                NoteFolder(name = dir.name, noteCount = count)
            }
            .orEmpty()
    }

    /** 统计全部 Markdown 笔记数量（包含根目录与所有文件夹）。 */
    suspend fun countAllNotes(): Int = withContext(Dispatchers.IO) {
        notesRoot.walkTopDown()
            .onEnter { dir ->
                !dir.name.startsWith(".") &&
                    !(dir.parentFile?.absolutePath == notesRoot.absolutePath && isImageDirectory(dir.name))
            }
            .count { it.isFile && it.isMarkdown() && !it.name.startsWith(".") }
    }

    /** 指定目录下是否已包含笔记（用于避免把已有笔记文件夹改成图片资源目录）。 */
    suspend fun hasNotesInDirectory(name: String): Boolean = withContext(Dispatchers.IO) {
        val dir = File(notesRoot, name)
        dir.isDirectory && dir.walkTopDown().any { it.isFile && it.isMarkdown() }
    }

    /**
     * 读取笔记列表，按最后修改时间倒序。
     *
     * @param folder 文件夹名；为 null 表示「全部笔记」（递归读取所有 .md 文件）
     */
    suspend fun getNotes(folder: String?): List<Note> = withContext(Dispatchers.IO) {
        val files = if (folder == null) {
            notesRoot.walkTopDown()
                .onEnter { dir ->
                    !dir.name.startsWith(".") &&
                        !(dir.parentFile?.absolutePath == notesRoot.absolutePath && isImageDirectory(dir.name))
                }
                .filter { it.isFile && it.isMarkdown() && !it.name.startsWith(".") }
                .toList()
        } else {
            File(notesRoot, folder)
                .takeIf { it.isDirectory }
                ?.listFiles()
                ?.filter { it.isFile && it.isMarkdown() && !it.name.startsWith(".") }
                .orEmpty()
        }
        val pinned = notePinPreferences?.pinnedPaths?.value.orEmpty()
        files
            .map { file ->
                val relativePath = file.relativeTo(notesRoot).path
                file.toNote(isPinned = relativePath in pinned)
            }
            .sortedWith(
                compareByDescending<Note> { it.isPinned }
                    .thenByDescending { it.lastModified }
            )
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
            notePinPreferences?.renameFolder(oldName, targetName)
            try {
                noteIndexRepository?.syncFromDisk()
            } catch (_: Exception) {
                // 索引可重建，失败不影响文件操作
            }
            NoteFolder(targetName)
        }
    }

    /** 删除文件夹及其中的全部笔记。 */
    suspend fun deleteFolder(name: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(notesRoot, name)
            check(dir.isDirectory) { "文件夹「$name」不存在" }
            check(dir.deleteRecursively()) { "删除文件夹失败" }
            notePinPreferences?.removeFolder(name)
            try {
                noteIndexRepository?.syncFromDisk()
            } catch (_: Exception) {
                // 索引可重建，失败不影响文件操作
            }
            Unit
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
            val note = file.toNote()
            try {
                noteIndexRepository?.indexNoteFile(note.relativePath)
            } catch (_: Exception) {
                // 索引可重建，失败不影响文件操作
            }
            note
        }
    }

    /** 读取单篇笔记内容（UTF-8）。 */
    suspend fun readNote(relativePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveNoteFile(relativePath)
            check(file.isFile) { "笔记不存在" }
            file.readText()
        }
    }

    /**
     * 保存单篇笔记内容（覆盖写入 UTF-8）。
     * 与 Git 同步共享 [RepoLock]，并采用「同目录临时文件 + 原子 rename」避免写到一半被同步读取。
     */
    suspend fun saveNote(relativePath: String, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            repoLock.mutex.withLock {
                runCatching {
                    val file = resolveNoteFile(relativePath)
                    check(file.parentFile?.isDirectory == true) { "笔记所在文件夹不存在" }
                    val temp = File(file.parentFile, ".${file.name}.tmp")
                    temp.writeText(content)
                    if (!temp.renameTo(file)) {
                        file.writeText(content)
                        temp.delete()
                    }
                    try {
                        noteIndexRepository?.upsertContent(relativePath, content, file.lastModified())
                    } catch (_: Exception) {
                        // 索引可重建，失败不影响文件保存
                    }
                    Unit
                }
            }
        }

    /**
     * 按内容推导的标题重命名笔记文件（保持所在文件夹不变），返回新的相对路径。
     * 文件名与 [title] 一致时不做任何操作，直接返回原路径。
     */
    suspend fun renameNoteByTitle(relativePath: String, title: String): Result<String> =
        withContext(Dispatchers.IO) {
            repoLock.mutex.withLock {
                runCatching {
                    val source = resolveNoteFile(relativePath)
                    check(source.isFile) { "笔记不存在" }
                    val dir = source.parentFile ?: error("笔记所在文件夹不存在")
                    if (source.nameWithoutExtension.matchesNoteTitle(title)) return@runCatching relativePath
                    val target = uniqueNoteFile(dir, title)
                    check(source.renameTo(target)) { "重命名笔记失败" }
                    val newPath = target.relativeTo(notesRoot).path
                    notePinPreferences?.renamePath(relativePath, newPath)
                    try {
                        noteIndexRepository?.deleteNote(relativePath)
                        noteIndexRepository?.indexNoteFile(newPath)
                    } catch (_: Exception) {
                        // 索引可重建，失败不影响文件操作
                    }
                    newPath
                }
            }
        }

    /**
     * 手动重命名笔记：同时更新文件名与正文标题（若正文已有标题则改写标题行，否则在开头补一行 H1），
     * 确保编辑器按内容推导标题时不会把名称改回去。返回新的相对路径。
     */
    suspend fun renameNote(relativePath: String, newTitle: String): Result<String> =
        withContext(Dispatchers.IO) {
            repoLock.mutex.withLock {
                runCatching {
                    val source = resolveNoteFile(relativePath)
                    check(source.isFile) { "笔记不存在" }
                    val title = NoteTitle.sanitize(newTitle)
                    check(title.isNotEmpty()) { "笔记名称不能为空" }
                    val dir = source.parentFile ?: error("笔记所在文件夹不存在")
                    if (source.nameWithoutExtension == title) return@runCatching relativePath
                    val target = File(dir, "$title.md")
                    check(!target.exists()) { "当前文件夹已存在同名笔记「$title」" }

                    val updatedContent = replaceMarkdownTitle(source.readText(), title)
                    val temp = File(dir, ".${source.name}.tmp")
                    temp.writeText(updatedContent)
                    if (!temp.renameTo(source)) {
                        source.writeText(updatedContent)
                        temp.delete()
                    }
                    check(source.renameTo(target)) { "重命名笔记失败" }

                    val newPath = target.relativeTo(notesRoot).path
                    notePinPreferences?.renamePath(relativePath, newPath)
                    try {
                        noteIndexRepository?.deleteNote(relativePath)
                        noteIndexRepository?.indexNoteFile(newPath)
                    } catch (_: Exception) {
                        // 索引可重建，失败不影响文件操作
                    }
                    newPath
                }
            }
        }

    /** 移动笔记到指定文件夹（null 表示根目录）。目标位置已有同名笔记时失败，返回新的相对路径。 */
    suspend fun moveNote(relativePath: String, targetFolder: String?): Result<String> =
        withContext(Dispatchers.IO) {
            repoLock.mutex.withLock {
                runCatching {
                    val source = resolveNoteFile(relativePath)
                    check(source.isFile) { "笔记不存在" }
                    val targetDir = if (targetFolder == null) {
                        notesRoot
                    } else {
                        check(!isImageDirectory(targetFolder)) { "不能移动到图片资源目录" }
                        File(notesRoot, targetFolder).also {
                            check(it.isDirectory) { "目标文件夹「$targetFolder」不存在" }
                        }
                    }
                    if (source.parentFile?.absolutePath == targetDir.absolutePath) {
                        return@runCatching relativePath
                    }
                    val target = File(targetDir, source.name)
                    check(!target.exists()) { "目标文件夹已存在同名笔记「${source.nameWithoutExtension}」" }
                    check(source.renameTo(target)) { "移动笔记失败" }

                    val newPath = target.relativeTo(notesRoot).path
                    notePinPreferences?.renamePath(relativePath, newPath)
                    try {
                        noteIndexRepository?.deleteNote(relativePath)
                        noteIndexRepository?.indexNoteFile(newPath)
                    } catch (_: Exception) {
                        // 索引可重建，失败不影响文件操作
                    }
                    newPath
                }
            }
        }

    /** 删除单篇笔记，同时移除搜索索引与置顶记录。 */
    suspend fun deleteNote(relativePath: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            repoLock.mutex.withLock {
                runCatching {
                    val file = resolveNoteFile(relativePath)
                    check(file.isFile) { "笔记不存在" }
                    check(file.delete()) { "删除笔记失败" }
                    notePinPreferences?.removePath(relativePath)
                    try {
                        noteIndexRepository?.deleteNote(relativePath)
                    } catch (_: Exception) {
                        // 索引可重建，失败不影响删除操作
                    }
                    Unit
                }
            }
        }

    /** 把 Markdown 正文的标题改成 [title]：已有标题行则替换，否则在文档开头补一行 H1。 */
    private fun replaceMarkdownTitle(content: String, title: String): String {
        val lines = content.lines()
        val h1Index = lines.indexOfFirst { it.trim().startsWith("# ") }
        if (h1Index >= 0) {
            return lines.toMutableList().apply { this[h1Index] = "# $title" }.joinToString("\n")
        }
        val headingIndex = lines.indexOfFirst { Regex("^#{2,6}\\s+").containsMatchIn(it.trim()) }
        if (headingIndex >= 0) {
            return lines.toMutableList().apply { add(headingIndex, "# $title"); add(headingIndex + 1, "") }
                .joinToString("\n")
        }
        return if (content.isBlank()) "# $title\n\n" else "# $title\n\n$content"
    }

    /**
     * 文件名是否已与标题对应：完全一致，或是 [uniqueNoteFile] 生成的重名副本
     * `标题 (2)`、`标题 (3)`…，避免每次打开/保存都在 `(2)`、`(3)` 之间来回改名。
     */
    private fun String.matchesNoteTitle(title: String): Boolean {
        if (this == title) return true
        val prefix = "$title ("
        if (!startsWith(prefix) || !endsWith(")")) return false
        return substring(prefix.length, length - 1).toIntOrNull()?.let { it >= 2 } == true
    }

    /** 同目录下不冲突的笔记文件（标题重复时追加 " (2)"、" (3)"…）。 */
    private fun uniqueNoteFile(dir: File, title: String): File {
        var candidate = File(dir, "$title.md")
        var index = 2
        while (candidate.exists()) {
            candidate = File(dir, "$title ($index).md")
            index++
        }
        return candidate
    }

    /** 将相对路径解析为 notes 根目录内的 .md 文件，防止越权访问其他目录。 */
    private fun resolveNoteFile(relativePath: String): File {
        val root = notesRoot.canonicalFile
        val file = File(root, relativePath).canonicalFile
        check(file.path.startsWith(root.path + File.separator)) { "非法的笔记路径" }
        check(file.isMarkdown()) { "非法的笔记路径" }
        return file
    }

    private fun validateFolderName(name: String): String {
        val folderName = name.trim()
        check(folderName.isNotEmpty()) { "文件夹名称不能为空" }
        check(folderName != ALL_NOTES_NAME) { "「$ALL_NOTES_NAME」为保留名称" }
        check(!folderName.equals(NoteImageStore.MEDIA_DIR, ignoreCase = true)) { "「${NoteImageStore.MEDIA_DIR}」为保留名称" }
        check(folderName.length <= MAX_FOLDER_NAME_LENGTH) { "文件夹名称不能超过 $MAX_FOLDER_NAME_LENGTH 个字符" }
        check(!folderName.startsWith(".")) { "名称不能以 . 开头" }
        check(folderName.none { it in ILLEGAL_NAME_CHARS }) { "名称不能包含 \\ / : * ? \" < > |" }
        check(!isImageDirectory(folderName)) { "「$folderName」为保留的图片资源目录名" }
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

    private fun File.toNote(isPinned: Boolean = false): Note {
        val parentName = parentFile?.takeIf { it.absolutePath != notesRoot.absolutePath }?.name
        val noteTitle = nameWithoutExtension
        val preview = runCatching { buildNotePreview(readText(), noteTitle) }.getOrDefault("")
        return Note(
            title = noteTitle,
            folder = parentName,
            lastModified = lastModified(),
            relativePath = relativeTo(notesRoot).path,
            preview = preview,
            isPinned = isPinned
        )
    }

    companion object {
        const val ALL_NOTES_NAME = "全部笔记"
        const val DEFAULT_NOTE_TITLE = "未命名笔记"
        private const val MAX_FOLDER_NAME_LENGTH = 50
        private const val ILLEGAL_NAME_CHARS = "\\/:*?\"<>|"
    }
}
