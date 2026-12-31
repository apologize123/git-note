package com.git.note

import com.git.note.data.buildSearchSnippet
import com.git.note.data.findKeywordMatches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteSearchModelsTest {

    @Test
    fun findsCaseInsensitiveNonOverlappingMatches() {
        val ranges = findKeywordMatches("Note note NOTE", "note")
        assertEquals(listOf(0..3, 5..8, 10..13), ranges)
    }

    @Test
    fun snippetHighlightsMatchWithEllipsisOffset() {
        val content = "前".repeat(50) + "关键字" + "后".repeat(80)
        val matches = findKeywordMatches(content, "关键字")
        val snippet = buildSearchSnippet(content, "关键字", matches)!!
        assertTrue(snippet.text.startsWith("…"))
        val highlighted = snippet.highlightRanges.single()
        assertEquals("关键字", snippet.text.substring(highlighted.first, highlighted.last + 1))
    }
}
