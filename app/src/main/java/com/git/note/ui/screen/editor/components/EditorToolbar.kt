package com.git.note.ui.screen.editor.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.math.max
import kotlin.math.min

/**
 * 编辑器顶部快捷操作栏支持的 Markdown 操作。
 */
enum class MarkdownAction(val label: String, val symbol: String? = null) {
    BOLD("粗体"),
    ITALIC("斜体"),
    STRIKETHROUGH("删除线"),
    HEADING1("一级标题", "H1"),
    HEADING2("二级标题", "H2"),
    HEADING3("三级标题", "H3"),
    QUOTE("引用"),
    BULLET_LIST("无序列表"),
    ORDERED_LIST("有序列表"),
    TASK_LIST("任务列表"),
    INLINE_CODE("行内代码"),
    CODE_BLOCK("代码块"),
    LINK("链接"),
    IMAGE("图片"),
    IMAGE_LINK("网络图片"),
    TABLE("表格"),
    DIVIDER("分割线")
}

/** 工具栏操作对应的图标（标题类操作用文字符号展示，见 [MarkdownAction.symbol]）。 */
fun MarkdownAction.icon(): ImageVector = when (this) {
    MarkdownAction.BOLD -> Icons.Default.FormatBold
    MarkdownAction.ITALIC -> Icons.Default.FormatItalic
    MarkdownAction.STRIKETHROUGH -> Icons.Default.FormatStrikethrough
    MarkdownAction.QUOTE -> Icons.Default.FormatQuote
    MarkdownAction.BULLET_LIST -> Icons.AutoMirrored.Filled.FormatListBulleted
    MarkdownAction.ORDERED_LIST -> Icons.Default.FormatListNumbered
    MarkdownAction.TASK_LIST -> Icons.Default.Checklist
    MarkdownAction.INLINE_CODE -> Icons.Default.Code
    MarkdownAction.CODE_BLOCK -> Icons.Default.DataObject
    MarkdownAction.LINK -> Icons.Default.Link
    MarkdownAction.IMAGE -> Icons.Default.Image
    MarkdownAction.IMAGE_LINK -> Icons.Default.AddPhotoAlternate
    MarkdownAction.TABLE -> Icons.Default.TableChart
    MarkdownAction.DIVIDER -> Icons.Default.HorizontalRule
    MarkdownAction.HEADING1, MarkdownAction.HEADING2, MarkdownAction.HEADING3 -> Icons.Default.Code
}

/**
 * 将持久化的操作名顺序解析为完整的操作列表：
 * 已配置的操作保持配置顺序在前，未出现在配置中的（例如版本新增的操作）按默认顺序追加到末尾。
 */
fun resolveToolbarOrder(order: List<String>): List<MarkdownAction> {
    val all = MarkdownAction.entries
    val byName = all.associateBy { it.name }
    val configured = order.mapNotNull { byName[it] }.distinct()
    return configured + all.filter { it !in configured }
}

/**
 * 对当前输入内容执行 Markdown 快捷操作，返回新的 [TextFieldValue]（含调整后的选区/光标）。
 */
fun applyMarkdownAction(value: TextFieldValue, action: MarkdownAction): TextFieldValue = when (action) {
    MarkdownAction.BOLD -> wrapSelection(value, "**", "**", "粗体文字")
    MarkdownAction.ITALIC -> wrapSelection(value, "*", "*", "斜体文字")
    MarkdownAction.STRIKETHROUGH -> wrapSelection(value, "~~", "~~", "删除线文字")
    MarkdownAction.INLINE_CODE -> wrapSelection(value, "`", "`", "代码")
    MarkdownAction.LINK -> wrapSelection(value, "[", "](https://)", "链接文字")
    MarkdownAction.IMAGE -> wrapSelection(value, "![", "](https://)", "图片描述")
    MarkdownAction.IMAGE_LINK -> wrapSelection(value, "![", "](https://)", "图片描述")
    MarkdownAction.HEADING1 -> transformLines(value) { it.toggleHeading(1) }
    MarkdownAction.HEADING2 -> transformLines(value) { it.toggleHeading(2) }
    MarkdownAction.HEADING3 -> transformLines(value) { it.toggleHeading(3) }
    MarkdownAction.QUOTE -> transformLines(value) { it.togglePrefix("> ") }
    MarkdownAction.BULLET_LIST -> transformLines(value) { it.togglePrefix("- ") }
    MarkdownAction.ORDERED_LIST -> transformLines(value) { it.toggleOrderedList() }
    MarkdownAction.TASK_LIST -> transformLines(value) { it.togglePrefix("- [ ] ") }
    MarkdownAction.CODE_BLOCK -> insertBlock(value, "```\n代码块\n```", selectText = "代码块")
    MarkdownAction.TABLE -> insertBlock(value, "| 列 1 | 列 2 |\n| --- | --- |\n| 内容 | 内容 |")
    MarkdownAction.DIVIDER -> insertBlock(value, "---")
}

/** 在光标处插入一张图片的 Markdown 引用（独占一行）。 */
fun insertImageMarkdown(value: TextFieldValue, relativePath: String): TextFieldValue =
    insertBlock(value, "![图片]($relativePath)")

/** 校验网络图片链接是否可用（仅接受 http/https 开头、含主机名且不含空白的地址）。 */
fun isValidImageLink(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
    val lower = trimmed.lowercase()
    val host = when {
        lower.startsWith("https://") -> trimmed.substring("https://".length)
        lower.startsWith("http://") -> trimmed.substring("http://".length)
        else -> return false
    }.substringBefore('/').substringBefore('?').substringBefore('#')
    return host.isNotBlank() && host.contains('.')
}

/**
 * 在光标处插入一张网络图片的 Markdown 引用（独占一行）：`![描述](url)`。
 * 描述为空时使用默认文字「图片」。
 */
fun insertImageLinkMarkdown(
    value: TextFieldValue,
    url: String,
    description: String
): TextFieldValue {
    val alt = description.trim().ifEmpty { "图片" }.replace("]", "\\]")
    return insertBlock(value, "![$alt](${url.trim()})")
}

/** 用成对标记包裹选区（无选区时插入占位文字并选中）；若选区已被该标记包裹则取消包裹。 */
private fun wrapSelection(
    value: TextFieldValue,
    startMarker: String,
    endMarker: String,
    placeholder: String
): TextFieldValue {
    val text = value.text
    val start = min(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val end = max(value.selection.start, value.selection.end).coerceIn(0, text.length)

    val alreadyWrapped = start >= startMarker.length &&
        end + endMarker.length <= text.length &&
        text.regionMatches(start - startMarker.length, startMarker, 0, startMarker.length) &&
        text.regionMatches(end, endMarker, 0, endMarker.length)
    if (alreadyWrapped) {
        val newText = text.removeRange(end, end + endMarker.length)
            .removeRange(start - startMarker.length, start)
        return TextFieldValue(
            text = newText,
            selection = TextRange(start - startMarker.length, end - startMarker.length)
        )
    }

    val selected = if (start == end) placeholder else text.substring(start, end)
    val newText = text.replaceRange(start, end, startMarker + selected + endMarker)
    val newStart = start + startMarker.length
    return TextFieldValue(
        text = newText,
        selection = TextRange(newStart, newStart + selected.length)
    )
}

/** 对选区覆盖的每一行（无选区时为光标所在行）做行级变换，并尽量保持光标/选区位置。 */
private fun transformLines(value: TextFieldValue, transform: (String) -> String): TextFieldValue {
    val text = value.text
    val start = min(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val end = max(value.selection.start, value.selection.end).coerceIn(0, text.length)

    val blockStart = text.lastIndexOf('\n', start - 1).let { if (it == -1) 0 else it + 1 }
    val blockEnd = text.indexOf('\n', end).let { if (it == -1) text.length else it }
    val block = text.substring(blockStart, blockEnd)
    val oldLines = block.split("\n")
    val newLines = oldLines.map(transform)
    val transformed = newLines.joinToString("\n")
    val newText = text.replaceRange(blockStart, blockEnd, transformed)
    val blockLimit = blockStart + transformed.length

    val newStart = (start + (newLines.first().length - oldLines.first().length))
        .coerceIn(blockStart, blockLimit)
    val newEnd = (end + (transformed.length - block.length))
        .coerceIn(blockStart, blockLimit)
    val selection = if (start == end) TextRange(newStart, newStart) else TextRange(newStart, newEnd)
    return TextFieldValue(text = newText, selection = selection)
}

/** 在光标处插入块级内容，必要时补齐前后换行；[selectText] 非空时选中插入内容中第一次出现的该文字。 */
private fun insertBlock(
    value: TextFieldValue,
    block: String,
    selectText: String? = null
): TextFieldValue {
    val text = value.text
    val start = min(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val end = max(value.selection.start, value.selection.end).coerceIn(0, text.length)

    val leadingNewline = start > 0 && text[start - 1] != '\n'
    fun trailingNewline() = end < text.length && text[end] != '\n'

    val insertion = buildString {
        if (leadingNewline) append('\n')
        append(block)
        if (trailingNewline()) append('\n')
    }
    val newText = text.replaceRange(start, end, insertion)
    val selection = if (selectText != null) {
        val index = insertion.indexOf(selectText)
        if (index >= 0) {
            val rangeStart = start + index
            TextRange(rangeStart, rangeStart + selectText.length)
        } else {
            val cursor = start + insertion.length
            TextRange(cursor, cursor)
        }
    } else {
        val cursor = start + insertion.length
        TextRange(cursor, cursor)
    }
    return TextFieldValue(text = newText, selection = selection)
}

private fun String.togglePrefix(prefix: String): String =
    if (startsWith(prefix)) removePrefix(prefix) else prefix + this

private fun String.toggleHeading(level: Int): String {
    val target = "#".repeat(level) + " "
    if (startsWith(target)) return removePrefix(target)
    val stripped = replaceFirst(HEADING_PREFIX_REGEX, "")
    return target + stripped
}

private fun String.toggleOrderedList(): String =
    if (ORDERED_LIST_REGEX.containsMatchIn(this)) {
        ORDERED_LIST_REGEX.replaceFirst(this, "")
    } else {
        "1. $this"
    }

private val HEADING_PREFIX_REGEX = Regex("^#{1,6}\\s+")
private val ORDERED_LIST_REGEX = Regex("^\\d+\\.\\s+")
