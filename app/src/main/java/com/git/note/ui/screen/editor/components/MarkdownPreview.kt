package com.git.note.ui.screen.editor.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.git.note.data.EditorFontSizes
import com.git.note.data.NoteImageStore
import com.git.note.data.findKeywordMatches
import com.mikepenz.markdown.compose.Markdown
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.ImageData
import com.mikepenz.markdown.model.ImageTransformer
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.rememberMarkdownState
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.getTextInNode
import org.koin.compose.koinInject

/**
 * Markdown 渲染预览（支持 GFM：标题、列表、表格、代码块、引用等）。
 * - 使用 retainState 在内容变化时保留上一次解析结果，避免实时输入时闪烁；
 * - 文本可长按选择、复制（SelectionContainer）；
 * - 通过 [LocalImageTransformer] 加载笔记私有目录中的本机图片（`media/xxx.jpg`）；
 * - 正文与一~六级标题字号跟随设置页配置的 [EditorFontSizes]。
 */
@Composable
fun MarkdownPreview(
    content: String,
    modifier: Modifier = Modifier,
    fontSizes: EditorFontSizes = EditorFontSizes(),
    /** 点击任务列表复选框时回调对应行号（0 起始，按原始 Markdown 的行计数） */
    onToggleTask: ((lineIndex: Int) -> Unit)? = null,
    /** 搜索打开笔记时传入的关键字，用于在预览中高亮全部出现位置 */
    highlightKeyword: String? = null
) {
    val imageStore = koinInject<NoteImageStore>()
    val imageTransformer = remember(imageStore) { LocalImageTransformer(imageStore) }
    // 容错处理 -[] / -[ ] / -[x] 等不规范写法，统一成 GFM 任务列表语法，预览时才能识别为复选框
    val markdownContent = remember(content) { normalizeTaskLists(content) }
    val markdownState = rememberMarkdownState(content = markdownContent, retainState = true)
    val scrollState = rememberScrollState()
    val typography = markdownTypographyFor(fontSizes)
    // 覆盖默认 checkbox 组件：默认实现只把 [ ] / [x] 当普通文本绘制，
    // 这里改为真正可点击的复选框图标，并兼容大写 [X]
    val currentOnToggleTask by rememberUpdatedState(onToggleTask)
    val components = remember {
        markdownComponents(
            checkbox = { model ->
                val marker = model.node.getTextInNode(model.content)
                val checked = marker.contains('x') || marker.contains('X')
                val start = model.node.startOffset.coerceIn(0, model.content.length)
                val lineIndex = model.content.take(start).count { it == '\n' }
                Box(
                    modifier = Modifier
                        .padding(end = 2.dp)
                        .size(28.dp)
                        .toggleable(
                            value = checked,
                            enabled = currentOnToggleTask != null,
                            role = Role.Checkbox,
                            onValueChange = { currentOnToggleTask?.invoke(lineIndex) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (checked) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        contentDescription = if (checked) "已完成" else "未完成",
                        tint = if (checked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )
    }

    val highlightBackground = MaterialTheme.colorScheme.primaryContainer
    val highlightForeground = MaterialTheme.colorScheme.onPrimaryContainer
    val annotator = remember(highlightKeyword, highlightBackground, highlightForeground) {
        val keyword = highlightKeyword?.trim()?.takeIf { it.isNotEmpty() }
        if (keyword == null) {
            markdownAnnotator()
        } else {
            markdownAnnotator(
                annotate = { content, child ->
                    if (child.type != MarkdownTokenTypes.TEXT) return@markdownAnnotator false
                    val text = child.getUnescapedTextInNode(content)
                    val matches = findKeywordMatches(text, keyword)
                    if (matches.isEmpty()) return@markdownAnnotator false
                    var cursor = 0
                    matches.forEach { range ->
                        if (range.first > cursor) append(text.substring(cursor, range.first))
                        pushStyle(SpanStyle(background = highlightBackground, color = highlightForeground))
                        append(text.substring(range.first, range.last + 1))
                        pop()
                        cursor = range.last + 1
                    }
                    if (cursor < text.length) append(text.substring(cursor))
                    true
                }
            )
        }
    }

    SelectionContainer(modifier = modifier) {
        Box(modifier = Modifier.verticalScroll(scrollState)) {
            Markdown(
                markdownState = markdownState,
                colors = markdownColor(),
                typography = typography,
                imageTransformer = imageTransformer,
                components = components,
                annotator = annotator,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )
        }
    }
}

/** 任务列表行：匹配 `- [ ]`、`- [x]`、`- [X]` 以及缺少空格的 `-[]`、`- [ ]` 等写法。 */
private val TASK_LIST_LINE_REGEX = Regex("(?m)^(\\s*[-*+])\\s*\\[\\s*([xX]?)\\s*\\](?=\\s|$)")

private fun normalizeTaskLists(markdown: String): String =
    TASK_LIST_LINE_REGEX.replace(markdown) { match ->
        val bullet = match.groupValues[1]
        val checked = match.groupValues[2].isNotEmpty()
        "$bullet [${if (checked) "x" else " "}]"
    }

/** 根据设置的字号生成预览排版：正文字号作用于正文/段落/列表/表格/引用，一级~六级标题各自可调。 */
@Composable
private fun markdownTypographyFor(fontSizes: EditorFontSizes): MarkdownTypography {
    val base = MaterialTheme.typography.bodyLarge.copy(
        fontSize = fontSizes.previewBodySp.sp,
        lineHeight = fontSizes.previewBodyLineHeightSp.sp
    )
    val codeSize = (fontSizes.previewBodySp - 1f).coerceAtLeast(8f)
    val code = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = codeSize.sp,
        lineHeight = (codeSize * 1.4f).sp
    )
    fun headingStyle(baseStyle: androidx.compose.ui.text.TextStyle, level: Int) = baseStyle.copy(
        fontSize = fontSizes.headingSp(level).sp,
        lineHeight = (fontSizes.headingSp(level) * 1.25f).sp
    )
    val material = MaterialTheme.typography
    return markdownTypography(
        h1 = headingStyle(material.displayLarge, 1),
        h2 = headingStyle(material.displayMedium, 2),
        h3 = headingStyle(material.displaySmall, 3),
        h4 = headingStyle(material.headlineMedium, 4),
        h5 = headingStyle(material.headlineSmall, 5),
        h6 = headingStyle(material.titleLarge, 6),
        text = base,
        paragraph = base,
        ordered = base,
        bullet = base,
        list = base,
        table = base,
        code = code,
        inlineCode = base.copy(fontFamily = FontFamily.Monospace),
        quote = base.copy(fontStyle = FontStyle.Italic)
    )
}

/**
 * 将 Markdown 图片链接解析为 notes 目录内的本地文件，或网络图片地址（http/https），
 * 并用 Coil 异步加载；其他无法识别的链接返回 null（不渲染）。
 */
private class LocalImageTransformer(
    private val imageStore: NoteImageStore
) : ImageTransformer {

    @Composable
    override fun transform(link: String): ImageData? {
        val raw = link.trim()
        val file = remember(raw) { imageStore.resolveLocalFile(raw) }
        val data: Any? = when {
            file != null -> file
            isRemoteImageLink(raw) -> raw
            else -> null
        } ?: return null
        val context = LocalPlatformContext.current
        val painter = rememberAsyncImagePainter(
            model = ImageRequest.Builder(context)
                .data(data)
                // 本地图片按原始尺寸加载，网络图片按屏宽解码以节省内存
                .apply { if (file != null) size(coil3.size.Size.ORIGINAL) }
                .build()
        )
        return ImageData(
            painter = painter,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp),
            contentScale = ContentScale.Fit
        )
    }

    private fun isRemoteImageLink(link: String): Boolean {
        val lower = link.lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    @Composable
    override fun intrinsicSize(painter: Painter): Size {
        if (painter is AsyncImagePainter) {
            val state by painter.state.collectAsState()
            state.painter?.intrinsicSize?.let { return it }
        }
        return painter.intrinsicSize
    }
}
