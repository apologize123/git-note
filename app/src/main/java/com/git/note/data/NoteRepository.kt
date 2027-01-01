package com.git.note.data

import com.git.note.data.git.RepoLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** 原子保存笔记后的结果：最终路径、是否发生自动改名，以及改名相关的非致命提示。 */
data class SavedNote(
    val relativePath: String,
    val renamed: Boolean = false,
    val warning: String? = null,
)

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
        repoLock.mutex.withLock {
            runCatching {
                val folderName = validateFolderName(name)
                val dir = File(notesRoot, folderName)
                check(!dir.exists()) { "文件夹「$folderName」已存在" }
                check(dir.mkdirs()) { "创建文件夹失败" }
                NoteFolder(folderName)
            }
        }
    }

    /** 重命名文件夹，名称不合法、已存在或原文件夹不存在时返回失败。 */
    suspend fun renameFolder(oldName: String, newName: String): Result<NoteFolder> =
        withContext(Dispatchers.IO) {
            val result = repoLock.mutex.withLock {
                runCatching {
                    val targetName = validateFolderName(newName)
                    val dir = resolveVisibleFolder(oldName)
                    check(targetName != oldName) { "新名称与原名称相同" }
                    val target = File(notesRoot, targetName)
                    check(!target.exists()) { "文件夹「$targetName」已存在" }
                    check(dir.renameTo(target)) { "重命名失败" }
                    try {
                        notePinPreferences?.renameFolder(oldName, targetName)
                    } catch (_: Exception) {
                        // 置顶偏好失败不影响文件夹改名
                    }
                    NoteFolder(targetName)
                }
            }
            if (result.isSuccess) {
                try {
                    noteIndexRepository?.syncFromDisk()
                } catch (_: Exception) {
                    // 索引可重建，失败不影响文件操作
                }
            }
            result
        }

    /** 删除文件夹及其中的全部笔记。 */
    suspend fun deleteFolder(name: String): Result<Unit> = withContext(Dispatchers.IO) {
        val result = repoLock.mutex.withLock {
            runCatching {
                val dir = resolveVisibleFolder(name)
                check(dir.deleteRecursively()) { "删除文件夹失败" }
                try {
                    notePinPreferences?.removeFolder(name)
                } catch (_: Exception) {
                    // 置顶偏好失败不影响文件夹删除
                }
                Unit
            }
        }
        if (result.isSuccess) {
            try {
                noteIndexRepository?.syncFromDisk()
            } catch (_: Exception) {
                // 索引可重建，失败不影响文件操作
            }
        }
        result
    }

    /**
     * 新建一篇 Markdown 笔记。
     *
     * @param folder 目标文件夹名；为 null 时创建在 notes 根目录
     */
    suspend fun createNote(folder: String?): Result<Note> = withContext(Dispatchers.IO) {
        repoLock.mutex.withLock {
            runCatching {
                val dir = if (folder == null) {
                    notesRoot
                } else {
                    resolveVisibleFolder(folder)
                }
                val title = generateUniqueTitle(dir)
                val file = File(dir, "$title.md")
                check(!file.exists()) { "创建笔记失败" }
                writeTextAtomically(file, "# $title\n\n")
                val note = file.toNote()
                try {
                    noteIndexRepository?.indexNoteFile(note.relativePath)
                } catch (_: Exception) {
                    // 索引可重建，失败不影响文件操作
                }
                note
            }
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
     * 原文件不存在时失败，不会重建已被移动或删除的旧路径。
     */
    suspend fun saveNote(relativePath: String, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            repoLock.mutex.withLock {
                runCatching {
                    val file = resolveNoteFile(relativePath)
                    check(file.isFile) { "笔记不存在或已被移动" }
                    check(file.parentFile?.isDirectory == true) { "笔记所在文件夹不存在" }
                    writeTextAtomically(file, content)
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
     * 原子保存笔记：写入内容，并在 [autoRename] 为 true 时按 [title] 同步改名。
     *
     * 写入、按标题改名、置顶路径迁移与索引更新都在同一次 [RepoLock] 临界区内完成，
     * 避免保存与改名分两次加锁时被 Git 同步插入，或并发保存把旧路径重新创建出来。
     * 原文件不存在时直接失败，绝不重建旧路径。
     *
     * @return 最终路径与改名结果；内容已保存成功但自动改名失败时，[SavedNote.warning] 携带提示。
     */
    suspend fun saveNoteWithTitle(
        relativePath: String,
        content: String,
        title: String,
        autoRename: Boolean = true,
    ): Result<SavedNote> =
        withContext(Dispatchers.IO) {
            repoLock.mutex.withLock {
                runCatching {
                    val source = resolveNoteFile(relativePath)
                    check(source.isFile) { "笔记不存在或已被移动" }
                    writeTextAtomically(source, content)

                    var finalFile = source
                    var finalPath = relativePath
                    var renamed = false
                    var warning: String? = null
                    if (autoRename) {
                        try {
                            val outcome = renameByTitleLocked(source, relativePath, title)
                            finalFile = outcome.file
                            finalPath = outcome.relativePath
                            renamed = outcome.renamed
                        } catch (e: Exception) {
                            warning = e.message ?: "重命名笔记失败"
                        }
                    }

                    if (renamed) {
                        applyRenameSideEffects(relativePath, finalPath)
                    } else {
                        try {
                            noteIndexRepository?.upsertContent(
                                relativePath = relativePath,
                                content = content,
                                lastModified = finalFile.lastModified(),
                            )
                        } catch (_: Exception) {
                            // 索引可重建，失败不影响文件保存
                        }
                    }
                    SavedNote(finalPath, renamed = renamed, warning = warning)
                }
            }
        }

    /**
     * 按内容推导的标题重命名笔记文件（保持所在文件夹不变），返回新的相对路径。
     * 文件名已与 [title] 对应时不做任何操作；目标文件名已被同目录其他笔记占用时也保持原名，
     * 不自动追加 `(2)` 生成副本（手动重命名仍由 [renameNote] 明确提示重名）。
     */
    suspend fun renameNoteByTitle(relativePath: String, title: String): Result<String> =
        withContext(Dispatchers.IO) {
            repoLock.mutex.withLock {
                runCatching {
                    val source = resolveNoteFile(relativePath)
                    check(source.isFile) { "笔记不存在" }
                    val outcome = renameByTitleLocked(source, relativePath, title)
                    if (outcome.renamed) {
                        applyRenameSideEffects(relativePath, outcome.relativePath)
                    }
                    outcome.relativePath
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
                    writeTextAtomically(source, updatedContent)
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
                        resolveVisibleFolder(targetFolder)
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
     * 文件名是否已与标题对应：完全一致，或是历史版本自动重名时生成的副本名
     * `标题 (2)`、`标题 (3)`…；已有副本保持稳定，但不再新生成这类副本文件。
     */
    private fun String.matchesNoteTitle(title: String): Boolean {
        if (this == title) return true
        val prefix = "$title ("
        if (!startsWith(prefix) || !endsWith(")")) return false
        return substring(prefix.length, length - 1).toIntOrNull()?.let { it >= 2 } == true
    }

    private data class TitleRenameOutcome(
        val file: File,
        val relativePath: String,
        val renamed: Boolean,
    )

    /** 必须已持有 [RepoLock]。只做文件名判断与重命名，不更新置顶/索引等派生状态。 */
    private fun renameByTitleLocked(source: File, relativePath: String, title: String): TitleRenameOutcome {
        val dir = source.parentFile ?: error("笔记所在文件夹不存在")
        if (source.nameWithoutExtension.matchesNoteTitle(title)) {
            return TitleRenameOutcome(source, relativePath, renamed = false)
        }
        val target = File(dir, "$title.md")
        if (target.exists()) {
            return TitleRenameOutcome(source, relativePath, renamed = false)
        }
        check(source.renameTo(target)) { "重命名笔记失败" }
        val newPath = target.relativeTo(notesRoot).path
        return TitleRenameOutcome(target, newPath, renamed = true)
    }

    /** 改名成功后迁移置顶路径并更新索引；派生状态失败不影响已完成的文件改名。 */
    private suspend fun applyRenameSideEffects(oldPath: String, newPath: String) {
        try {
            notePinPreferences?.renamePath(oldPath, newPath)
        } catch (_: Exception) {
            // 置顶偏好失败不影响文件改名
        }
        try {
            noteIndexRepository?.deleteNote(oldPath)
            noteIndexRepository?.indexNoteFile(newPath)
        } catch (_: Exception) {
            // 索引可重建，失败不影响文件改名
        }
    }

    /** 先写同目录临时文件并 fsync，再原子替换目标文件；失败时清理临时文件。 */
    private fun writeTextAtomically(target: File, content: String) {
        val parent = target.parentFile ?: error("笔记所在文件夹不存在")
        val temp = File(parent, ".mynote-tmp-${target.name}")
        try {
            FileOutputStream(temp).use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            try {
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    /** 解析仓库写操作可访问的现有可见文件夹：必须在 notes 内，且不是隐藏目录或图片资源目录。 */
    private fun resolveVisibleFolder(name: String): File {
        val root = notesRoot.canonicalFile
        val dir = File(root, name).canonicalFile
        check(dir.path.startsWith(root.path + File.separator)) { "非法的文件夹路径" }
        check(dir.isDirectory) { "文件夹「$name」不存在" }
        check(!dir.name.startsWith(".")) { "不能操作隐藏目录「${dir.name}」" }
        check(!isImageDirectory(dir.name)) { "不能操作图片资源目录「${dir.name}」" }
        return dir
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
