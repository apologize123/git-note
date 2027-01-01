package com.git.note.data

/**
 * 从 Markdown 内容推导笔记标题（用于自动重命名 .md 文件）：
 * 1. 优先取第一个一级标题（`# 标题`）的文字；没有一级标题时，任意级别标题（`##` ~ `######`）也可作为标题；
 * 2. 没有任何标题时，取第一段（首个非空正文行）的文字；
 * 3. 去掉行内 Markdown 标记、非法文件名字符，并限制最大长度，避免标题过长。
 */
object NoteTitle {

    /** 推导不出的标题（空文档等） */
    const val DEFAULT_TITLE = "未命名笔记"

    /** 标题最大长度（字符数），超出截断并追加省略号 */
    const val MAX_LENGTH = 20

    private const val ELLIPSIS = "…"
    private val ILLEGAL_FILENAME_CHARS = "\\/:*?\"<>|".toSet()
    private val IMAGE_REGEX = Regex("!\\[([^\\]]*)]\\([^)]*\\)")
    private val LINK_REGEX = Regex("\\[([^\\]]*)]\\([^)]*\\)")
    private val INLINE_CODE_REGEX = Regex("(`+)([^`]*)\\1")
    private val EMPHASIS_REGEX = Regex("(\\*\\*|__|~~|\\*|_)")
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val HEADING_PREFIX_REGEX = Regex("^#{1,6}\\s+")
    private val ANY_HEADING_REGEX = Regex("^#{1,6}\\s+(.+)$")
    private val ORDERED_LIST_PREFIX_REGEX = Regex("^\\d+\\.\\s+")
    private val UNORDERED_LIST_PREFIX_REGEX = Regex("^[-*+]\\s+")
    private val TASK_LIST_PREFIX_REGEX = Regex("^- \\[[ xX]\\]\\s+")
    private val BLOCKQUOTE_PREFIX_REGEX = Regex("^>+\\s*")
    private val CONFLICT_MARKER_REGEX = Regex("^(<{7}|={7}|>{7}|\\|{7})(\\s.*)?$")

    /** 根据 Markdown 内容得到合法、不过长的笔记标题。 */
    fun fromMarkdown(content: String): String {
        val source = extractTitleSource(content) ?: return DEFAULT_TITLE
        return sanitize(source).ifEmpty { DEFAULT_TITLE }
    }

    private fun extractTitleSource(content: String): String? {
        // Git 冲突标记不是正文，尤其 `<<<<<<< HEAD` 不能被当成标题来源
        val lines = content.lines().filterNot { CONFLICT_MARKER_REGEX.matches(it.trim()) }

        // 1. 优先第一个一级标题（以单个 # + 空格开头）
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("# ")) {
                val text = stripInline(trimmed.removePrefix("# ").trim().trimEnd('#').trim())
                if (text.isNotBlank()) return text
            }
        }

        // 2. 没有一级标题时，任意级别标题（## ~ ######）也可以作为标题
        for (line in lines) {
            val trimmed = line.trim()
            val match = ANY_HEADING_REGEX.matchEntire(trimmed) ?: continue
            val text = stripInline(match.groupValues[1].trim().trimEnd('#').trim())
            if (text.isNotBlank()) return text
        }

        // 3. 没有标题时取第一段：第一个非空、非分隔线、非代码围栏的正文行
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) continue
            if (trimmed == "---" || trimmed == "***" || trimmed == "___") continue
            val stripped = stripBlockPrefix(trimmed)
            if (stripped.isBlank()) continue
            return stripped
        }
        return null
    }

    private fun stripBlockPrefix(line: String): String {
        var text = line
        text = text.replace(TASK_LIST_PREFIX_REGEX, "")
        text = text.replace(UNORDERED_LIST_PREFIX_REGEX, "")
        text = text.replace(ORDERED_LIST_PREFIX_REGEX, "")
        text = text.replace(BLOCKQUOTE_PREFIX_REGEX, "")
        text = text.replace(HEADING_PREFIX_REGEX, "")
        return stripInline(text)
    }

    private fun stripInline(text: String): String {
        var s = text
        s = IMAGE_REGEX.replace(s) { it.groupValues[1] }
        s = LINK_REGEX.replace(s) { it.groupValues[1] }
        s = INLINE_CODE_REGEX.replace(s) { it.groupValues[2] }
        s = EMPHASIS_REGEX.replace(s, "")
        s = HTML_TAG_REGEX.replace(s, "")
        return s.trim()
    }

    /** 清理文件名非法字符、合并空白、截断超长标题；仅由空白等组成时返回空字符串。 */
    fun sanitize(raw: String): String {
        val cleaned = buildString {
            for (ch in raw) {
                when {
                    ch in ILLEGAL_FILENAME_CHARS -> append(' ')
                    ch == '\n' || ch == '\r' || ch == '\t' -> append(' ')
                    else -> append(ch)
                }
            }
        }
        val normalized = cleaned.replace(Regex("\\s+"), " ").trim().trim('.', ' ')
        if (normalized.isEmpty()) return ""
        return truncate(normalized, MAX_LENGTH)
    }

    /** 按字符（码点）截断，超长时保留前 [max] 个字符并追加省略号。 */
    private fun truncate(text: String, max: Int): String {
        if (text.length <= max) return text
        var count = 0
        var endIndex = 0
        var index = 0
        while (index < text.length && count < max) {
            val step = Character.charCount(text.codePointAt(index))
            index += step
            endIndex = index
            count++
        }
        if (endIndex >= text.length) return text
        // 省略号本身占位时不超出 max + 1
        return text.substring(0, endIndex).trimEnd().trimEnd('.', ' ') + ELLIPSIS
    }
}
