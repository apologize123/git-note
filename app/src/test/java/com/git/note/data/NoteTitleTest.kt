package com.git.note.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteTitleTest {

    @Test
    fun `conflict markers are not used as the note title`() {
        val conflicted = """
            <<<<<<< HEAD
            本地内容
            =======
            远端内容
            >>>>>>> origin/main
        """.trimIndent()

        assertEquals("本地内容", NoteTitle.fromMarkdown(conflicted))
    }

    @Test
    fun `conflict markers before a heading do not hide the heading`() {
        val conflicted = """
            <<<<<<< HEAD
            # 我的笔记
            =======
            # 远端标题
            >>>>>>> origin/main
        """.trimIndent()

        assertEquals("我的笔记", NoteTitle.fromMarkdown(conflicted))
    }
}
