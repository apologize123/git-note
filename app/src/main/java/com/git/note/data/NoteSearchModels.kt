package com.git.note.data

/**
 * 搜索命中片段。
 *
 * @param text 展示的摘要文本（换行已替换为空格，首尾可能带省略号）
 * @param highlightRanges 关键字在 [text] 中的位置（inclusive，按字符偏移）
 */
data class SearchSnippet(
    val text: String,
    val highlightRanges: List<IntRange>
)

/**
 * 一篇笔记的搜索结果。
 *
 * @param titleMatches 标题中关键字出现位置
 * @param contentMatches 正文中关键字出现位置
 * @param snippet 正文命中处附近的摘要
 * @param firstMatchLine 正文第一处命中所在行号（1 起始）
 * @param totalMatches 标题 + 正文命中总次数
 */
data class NoteSearchResult(
    val note: Note,
    val titleMatches: List<IntRange>,
    val contentMatches: List<IntRange>,
    val snippet: SearchSnippet?,
    val firstMatchLine: Int?,
    val totalMatches: Int
)

/**
 * 全文索引当前状态（用于设置页展示与重建中状态反馈）。
 */
data class IndexStatus(
    val indexedCount: Int = 0,
    val diskCount: Int = 0,
    val isRebuilding: Boolean = false,
    val isStale: Boolean = false,
    val lastRebuiltAt: Long? = null,
    val lastError: String? = null
)

/**
 * 查找 [keyword] 在 [text] 中的所有非重叠出现位置（不区分大小写）。
 */
fun findKeywordMatches(text: String, keyword: String): List<IntRange> {
    if (keyword.isEmpty()) return emptyList()
    val ranges = mutableListOf<IntRange>()
    var startIndex = 0
    while (startIndex <= text.length - keyword.length) {
        val index = text.indexOf(keyword, startIndex, ignoreCase = true)
        if (index < 0) break
        ranges += index until (index + keyword.length)
        startIndex = index + keyword.length.coerceAtLeast(1)
    }
    return ranges
}

internal fun buildSearchSnippet(
    content: String,
    keyword: String,
    matches: List<IntRange>
): SearchSnippet? {
    val first = matches.firstOrNull() ?: return null
    val contextBefore = 30
    val contextAfter = 60
    val start = (first.first - contextBefore).coerceAtLeast(0)
    val end = (first.last + 1 + contextAfter).coerceAtMost(content.length)
    val raw = content.substring(start, end).replace('\n', ' ')
    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < content.length) "…" else ""
    val text = prefix + raw + suffix
    val ranges = findKeywordMatches(raw, keyword)
        .map { (it.first + prefix.length)..(it.last + prefix.length) }
    return SearchSnippet(text = text, highlightRanges = ranges)
}
