package com.git.note.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotePreviewTest {

    @Test
    fun stripsMarkdownAndSkipsTitleHeading() {
        val content = """
            # 周报

            **本周完成**：搜索功能与 [Git 同步](https://example.com)
            - 修复列表刷新
            ![截图](media/a.png)
        """.trimIndent()

        assertEquals(
            "本周完成：搜索功能与 Git 同步 修复列表刷新 截图",
            buildNotePreview(content, "周报")
        )
    }

    @Test
    fun skipsCodeBlocksAndTruncates() {
        val content = """
            ```kotlin
            val hidden = 1
            ```
            正文内容很长很长
        """.trimIndent()

        val preview = buildNotePreview(content, "笔记", maxLength = 4)
        assertEquals("正文内容…", preview)
    }

    @Test
    fun blankContentReturnsEmptyPreview() {
        assertEquals("", buildNotePreview("# 空笔记\n\n", "空笔记"))
        assertTrue(buildNotePreview("", "空笔记").isEmpty())
    }
}
