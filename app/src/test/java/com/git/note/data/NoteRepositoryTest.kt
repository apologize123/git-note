package com.git.note.data

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
