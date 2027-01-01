package com.git.note.data

/**
 * 从 Markdown 正文提取用于列表展示的纯文本摘要：
 * - 跳过代码块、分隔线与与文件名相同的标题行
 * - 去掉标题、引用、列表、任务框、图片、链接、内联代码和强调标记
 * - 合并空白并限制长度，避免长文占用列表空间
 */
internal fun buildNotePreview(
    content: String,
    title: String,
    maxLength: Int = 160
): String {
    if (content.isBlank()) return ""

    var inCodeBlock = false
    val parts = mutableListOf<String>()
    for (rawLine in content.lineSequence()) {
        val trimmed = rawLine.trim()
        if (trimmed.startsWith("```")) {
            inCodeBlock = !inCodeBlock
            continue
        }
        if (inCodeBlock || trimmed.isEmpty()) continue
        if (trimmed.matches(Regex("^[-*_]\\s*([-*_]\\s*){2,}$"))) continue

        var line = trimmed
        val headingMatch = Regex("^#{1,6}\\s+").find(line)
        if (headingMatch != null) {
            line = line.substring(headingMatch.range.last + 1).trim()
            if (line.trimEnd('#').trim() == title) continue
        }
        line = line.replace(Regex("^>+\\s*"), "")
        line = line.replace(Regex("^([-*+]|\\d+[.)])\\s+"), "")
        line = line.replace(Regex("^\\[[ xX]]\\s+"), "")
        // 图片：有 alt 文本时保留 alt，否则丢弃
        line = line.replace(Regex("!\\[([^\\]]*)]\\([^)]*\\)")) { match -> match.groupValues[1] }
        // 链接：只保留链接文字
        line = line.replace(Regex("\\[([^\\]]+)]\\([^)]*\\)")) { match -> match.groupValues[1] }
        line = line.replace(Regex("`([^`]*)`")) { match -> match.groupValues[1] }
        line = line.replace(Regex("(\\*\\*|__|~~|\\*|_)"), "")
        line = line.trim()
        if (line.isNotEmpty()) parts += line
    }

    val preview = parts.joinToString(" ")
        .replace(Regex("\\s+"), " ")
        .trim()
    return when {
        preview.isEmpty() -> ""
        preview.length <= maxLength -> preview
        else -> preview.take(maxLength).trimEnd() + "…"
    }
}
