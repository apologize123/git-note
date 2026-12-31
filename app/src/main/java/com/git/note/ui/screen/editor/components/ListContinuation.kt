package com.git.note.ui.screen.editor.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * 列表自动续行：
 * 在无序列表（`- ` / `* ` / `+ `）、有序列表（`1. `）、任务列表（`- [ ] `）项末尾回车时，
 * - 当前项有内容：自动在下一行生成同类型的列表标记（有序列表编号 +1）；
 * - 当前项没有内容：再回车则退出列表，把这一行转为普通空行。
 *
 * @param previous 输入前的内容
 * @param new 输入后的内容（来自输入法）
 * @return 调整后的内容；不满足触发条件时返回 null
 */
fun handleListContinuation(previous: TextFieldValue, new: TextFieldValue): TextFieldValue? {
    // 仅处理：光标处（无选区）输入了单个换行符
    if (previous.selection.start != previous.selection.end) return null
    if (new.selection.start != new.selection.end) return null
    if (new.text.length != previous.text.length + 1) return null

    val cursor = previous.selection.start.coerceIn(0, previous.text.length)
    if (new.text.getOrNull(cursor) != '\n') return null
    if (new.selection.start != cursor + 1) return null

    // 仅在行尾回车时触发（在行中间回车按普通换行处理）
    val nextCharIndex = cursor + 1
    if (nextCharIndex < new.text.length && new.text[nextCharIndex] != '\n') return null

    // 取回车所在行（不含换行符）
    val lineStart = new.text.lastIndexOf('\n', cursor - 1).let { if (it == -1) 0 else it + 1 }
    val line = new.text.substring(lineStart, cursor)

    val match = matchListLine(line) ?: return null
    val nextLineStart = cursor + 1

    return if (match.content.isBlank()) {
        // 空列表项再次换行：去掉列表标记，转为普通内容（保留缩进与空内容）
        val replacement = match.content + "\n"
        val newText = new.text.replaceRange(lineStart, nextLineStart, replacement)
        val newCursor = lineStart + match.content.length + 1
        TextFieldValue(text = newText, selection = TextRange(newCursor))
    } else {
        // 有内容：在下一行开头插入同类型列表标记
        val newText = new.text.replaceRange(nextLineStart, nextLineStart, match.nextPrefix)
        val newCursor = nextLineStart + match.nextPrefix.length
        TextFieldValue(text = newText, selection = TextRange(newCursor))
    }
}

private data class ListLineMatch(
    /** 当前行列表标记之后的内容 */
    val content: String,
    /** 下一行要插入的列表标记（含缩进） */
    val nextPrefix: String
)

private val TASK_LIST_REGEX = Regex("^(\\s*)- \\[[ xX]\\] (.*)$")
private val ORDERED_LIST_REGEX = Regex("^(\\s*)(\\d+)\\. (.*)$")
private val UNORDERED_LIST_REGEX = Regex("^(\\s*)([-*+]) (.*)$")

private fun matchListLine(line: String): ListLineMatch? {
    // 任务列表需先于无序列表判断，因为 `- [ ] ` 也满足无序列表前缀
    TASK_LIST_REGEX.matchEntire(line)?.let { m ->
        val (indent, content) = m.destructured
        return ListLineMatch(content, "$indent- [ ] ")
    }
    ORDERED_LIST_REGEX.matchEntire(line)?.let { m ->
        val indent = m.groupValues[1]
        val number = m.groupValues[2].toIntOrNull() ?: return@let
        val content = m.groupValues[3]
        return ListLineMatch(content, "$indent${number + 1}. ")
    }
    UNORDERED_LIST_REGEX.matchEntire(line)?.let { m ->
        val indent = m.groupValues[1]
        val bullet = m.groupValues[2]
        val content = m.groupValues[3]
        return ListLineMatch(content, "$indent$bullet ")
    }
    return null
}
