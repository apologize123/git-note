package com.git.note.data

import com.git.note.data.git.RepoLock
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NoteRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `renaming by a title that already exists keeps the original file instead of creating a copy`() =
        runBlocking {
            val notes = File(folder.root, "dup-notes").apply { mkdirs() }
            File(notes, "Git Note.md").writeText("# Git Note\noriginal\n")
            File(notes, "新笔记.md").writeText("# Git Note\nsecond\n")
            val repository = NoteRepository(notes)

            val path = repository.renameNoteByTitle("新笔记.md", "Git Note").getOrThrow()

            assertEquals("新笔记.md", path)
            assertEquals(
                setOf("Git Note.md", "新笔记.md"),
                notes.listFiles()?.map { it.name }?.toSet(),
            )
            assertFalse(File(notes, "Git Note (2).md").exists())
            assertEquals("# Git Note\noriginal\n", File(notes, "Git Note.md").readText())
            assertEquals("# Git Note\nsecond\n", File(notes, "新笔记.md").readText())
            // 内容仍可继续正常保存
            repository.saveNote(path, "# Git Note\nupdated\n").getOrThrow()
            assertEquals("# Git Note\nupdated\n", File(notes, "新笔记.md").readText())
        }

    @Test
    fun `manual rename still rejects an existing title without creating a copy`() = runBlocking {
        val notes = File(folder.root, "manual-notes").apply { mkdirs() }
        File(notes, "已存在.md").writeText("# 已存在\n")
        File(notes, "待改名.md").writeText("# 待改名\n")
        val repository = NoteRepository(notes)

        val result = repository.renameNote("待改名.md", "已存在")

        assertTrue(result.isFailure)
        assertTrue(File(notes, "待改名.md").isFile)
        assertEquals(
            setOf("已存在.md", "待改名.md"),
            notes.listFiles()?.map { it.name }?.toSet(),
        )
    }

    @Test
    fun `renaming and saving a note with spaces works from an aliased storage root`() = runBlocking {
        // Android exposes the app data dir through both /data/user/0 and /data/data aliases.
        // Simulate that mismatch: rootDir is a symlink, canonicalFile resolves to the real dir.
        val realNotes = File(folder.root, "real-notes").apply { mkdirs() }
        val alias = File(folder.root, "aliased-notes")
        val linked = runCatching {
            Files.createSymbolicLink(alias.toPath(), realNotes.toPath())
        }.isSuccess
        assumeTrue("symbolic links are not supported on this filesystem", linked)

        File(realNotes, "Git Note.md").writeText("# Git Note\n")
        File(realNotes, "Git Note (2).md").writeText("# Git Note\n")

        val repository = NoteRepository(alias)

        // A duplicate-suffix file already matches the heading and must keep its name.
        val unchanged = repository.renameNoteByTitle("Git Note (2).md", "Git Note").getOrThrow()
        assertEquals("Git Note (2).md", unchanged)

        val renamedPath = repository.renameNoteByTitle("Git Note (2).md", "我的 笔记").getOrThrow()
        assertFalse("relative path must not escape notes root: $renamedPath", renamedPath.contains(".."))
        assertEquals("我的 笔记.md", renamedPath)
        assertTrue(File(realNotes, renamedPath).isFile)

        repository.saveNote(renamedPath, "# 我的 笔记\nupdated\n").getOrThrow()
        assertEquals("# 我的 笔记\nupdated\n", File(realNotes, renamedPath).readText())

        val manualPath = repository.renameNote(renamedPath, "修改 文件").getOrThrow()
        assertEquals("修改 文件.md", manualPath)
        repository.saveNote(manualPath, "# 修改 文件\nupdated again\n").getOrThrow()
        assertEquals("# 修改 文件\nupdated again\n", File(realNotes, manualPath).readText())
    }

    @Test
    fun `atomic save writes content and renames by title under a single operation`() = runBlocking {
        val notes = File(folder.root, "atomic-save").apply { mkdirs() }
        File(notes, "旧 标题.md").writeText("# 旧 标题\n")
        val repository = NoteRepository(notes)

        val saved = repository.saveNoteWithTitle(
            relativePath = "旧 标题.md",
            content = "# 新 标题\n正文\n",
            title = "新 标题",
        ).getOrThrow()

        assertEquals("新 标题.md", saved.relativePath)
        assertTrue(saved.renamed)
        assertNull(saved.warning)
        assertFalse(File(notes, "旧 标题.md").exists())
        assertEquals("# 新 标题\n正文\n", File(notes, "新 标题.md").readText())
        assertEquals(
            listOf("新 标题.md"),
            notes.listFiles().orEmpty().filter { it.isFile }.map { it.name },
        )
    }

    @Test
    fun `saving a missing source fails without recreating the old path`() = runBlocking {
        val notes = File(folder.root, "missing-source").apply { mkdirs() }
        val repository = NoteRepository(notes)

        val result = repository.saveNoteWithTitle(
            relativePath = "已被移动.md",
            content = "# 已移动\n",
            title = "已移动",
        )

        assertTrue(result.isFailure)
        assertTrue(notes.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `auto rename can be disabled and existing target keeps the original file`() = runBlocking {
        val notes = File(folder.root, "keep-name").apply { mkdirs() }
        File(notes, "冲突文件.md").writeText("# 冲突文件\n")
        File(notes, "目标.md").writeText("# 目标\n")
        val repository = NoteRepository(notes)

        val disabled = repository.saveNoteWithTitle(
            relativePath = "冲突文件.md",
            content = "# 新标题\n",
            title = "新标题",
            autoRename = false,
        ).getOrThrow()
        assertEquals("冲突文件.md", disabled.relativePath)
        assertFalse(disabled.renamed)
        assertFalse(File(notes, "新标题.md").exists())

        val targetExists = repository.saveNoteWithTitle(
            relativePath = "冲突文件.md",
            content = "# 目标\n已更新\n",
            title = "目标",
        ).getOrThrow()
        assertEquals("冲突文件.md", targetExists.relativePath)
        assertFalse(targetExists.renamed)
        assertEquals("# 目标\n已更新\n", File(notes, "冲突文件.md").readText())
        assertEquals("# 目标\n", File(notes, "目标.md").readText())
    }

    @Test
    fun `concurrent saves of the same source never recreate the renamed old path`() = runBlocking {
        val notes = File(folder.root, "concurrent-save").apply { mkdirs() }
        File(notes, "草稿.md").writeText("# 草稿\n")
        val repository = NoteRepository(notes)

        val results = (1..16).map { index ->
            async(Dispatchers.IO) {
                repository.saveNoteWithTitle(
                    relativePath = "草稿.md",
                    content = "# 并发 $index\n",
                    title = "并发 $index",
                )
            }
        }.awaitAll()

        assertEquals(1, results.count { it.isSuccess })
        val markdownFiles = notes.listFiles().orEmpty().filter { it.isFile && it.extension == "md" }
        assertEquals(1, markdownFiles.size)
        assertFalse(File(notes, "草稿.md").exists())
        assertTrue(markdownFiles.single().name.startsWith("并发 "))
        assertTrue(notes.listFiles().orEmpty().none { it.name.startsWith(".mynote-tmp-") })
    }

    @Test
    fun `create note and folder wait for the shared repository lock`() = runBlocking {
        val notes = File(folder.root, "locked-create").apply { mkdirs() }
        val lock = RepoLock()
        val repository = NoteRepository(notes, repoLock = lock)
        lock.mutex.lock()
        try {
            val noteJob = async(Dispatchers.IO) { repository.createNote(null) }
            val folderJob = async(Dispatchers.IO) { repository.createFolder("工作") }
            delay(80)
            assertFalse(noteJob.isCompleted)
            assertFalse(folderJob.isCompleted)
            lock.mutex.unlock()
            assertTrue(noteJob.await().isSuccess)
            assertTrue(folderJob.await().isSuccess)
        } finally {
            if (lock.mutex.isLocked) lock.mutex.unlock()
        }

        assertEquals("# 未命名笔记\n\n", File(notes, "未命名笔记.md").readText())
        assertTrue(File(notes, "工作").isDirectory)
        assertTrue(notes.listFiles().orEmpty().none { it.name.startsWith(".mynote-tmp-") })
    }

    @Test
    fun `rename and delete folder wait for lock and reject image or escaping folders`() = runBlocking {
        val notes = File(folder.root, "locked-folder").apply { mkdirs() }
        File(notes, "media").apply { mkdirs() }
        File(notes, "旧目录").apply { mkdirs() }
        val lock = RepoLock()
        val repository = NoteRepository(notes, repoLock = lock)

        assertTrue(repository.renameFolder("media", "新目录").isFailure)
        assertTrue(repository.deleteFolder("media").isFailure)
        assertTrue(repository.deleteFolder("../outside").isFailure)
        assertTrue(File(notes, "media").isDirectory)

        lock.mutex.lock()
        try {
            val renameJob = async(Dispatchers.IO) { repository.renameFolder("旧目录", "新目录") }
            delay(80)
            assertFalse(renameJob.isCompleted)
            lock.mutex.unlock()
            assertEquals("新目录", renameJob.await().getOrThrow().name)
        } finally {
            if (lock.mutex.isLocked) lock.mutex.unlock()
        }
        assertFalse(File(notes, "旧目录").exists())
        assertTrue(File(notes, "新目录").isDirectory)
    }
}
