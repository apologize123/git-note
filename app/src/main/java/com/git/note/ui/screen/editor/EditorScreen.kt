package com.git.note.ui.screen.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.git.note.data.findKeywordMatches
import com.git.note.ui.screen.editor.components.MarkdownAction
import com.git.note.ui.screen.editor.components.MarkdownPreview
import com.git.note.ui.screen.editor.components.icon
import com.git.note.ui.screen.editor.components.isValidImageLink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    state: EditorState,
    actions: EditorActions
) {
    val snackbarHostState = remember { SnackbarHostState() }

    // 系统图片选择器（Android 13+ 为 Photo Picker，低版本自动回落）
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) actions.onImagePicked(uri)
    }

    // 网络图片链接输入弹窗
    var showImageLinkDialog by remember { mutableStateOf(false) }

    if (showImageLinkDialog) {
        ImageLinkDialog(
            onDismiss = { showImageLinkDialog = false },
            onConfirm = { url, description ->
                actions.onInsertImageLink(url, description)
                showImageLinkDialog = false
            }
        )
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        actions.onMessageShown()
    }

    Scaffold(
        // edge-to-edge 下让整个编辑器避开输入法，避免键盘遮挡编辑内容
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = saveStatusText(state),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                actions = {
                    // 右上角模式按钮：点击循环切换 编辑 → 所见所得 → 预览
                    TextButton(onClick = actions.onCycleMode) {
                        Text(
                            text = state.mode.label,
                            maxLines = 1
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 快捷操作栏（预览模式下不需要）
            if (state.mode != EditorMode.PREVIEW && !state.isLoading && state.toolbarActions.isNotEmpty()) {
                EditorToolbar(
                    actions = state.toolbarActions,
                    onAction = { action ->
                        if (action == MarkdownAction.IMAGE) {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        } else if (action == MarkdownAction.IMAGE_LINK) {
                            showImageLinkDialog = true
                        } else {
                            actions.onToolbarAction(action)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider()
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    state.isLoading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }

                    state.mode == EditorMode.EDIT -> {
                        EditorPane(
                            state = state,
                            actions = actions,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    state.mode == EditorMode.SPLIT -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            EditorPane(
                                state = state,
                                actions = actions,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            VerticalDivider()
                            MarkdownPreview(
                                content = state.textFieldValue.text,
                                fontSizes = state.fontSizes,
                                onToggleTask = actions.onToggleTask,
                                highlightKeyword = state.highlightKeyword,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }

                    else -> {
                        MarkdownPreview(
                            content = state.textFieldValue.text,
                            fontSizes = state.fontSizes,
                            onToggleTask = actions.onToggleTask,
                            highlightKeyword = state.highlightKeyword,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

private fun saveStatusText(state: EditorState): String = when {
    state.isLoading -> "加载中…"
    state.isSaving -> "保存中…"
    state.isDirty -> "未保存"
    else -> "已保存"
}

/** 输入网络图片链接与可选描述的弹窗，确认后在光标处插入 `![描述](url)`。 */
@Composable
private fun ImageLinkDialog(
    onDismiss: () -> Unit,
    onConfirm: (url: String, description: String) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val trimmedUrl = url.trim()
    val urlValid = isValidImageLink(trimmedUrl)
    val showUrlError = trimmedUrl.isNotEmpty() && !urlValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "添加网络图片") },
        text = {
            Column {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = "图片链接") },
                    placeholder = { Text(text = "https://example.com/image.png") },
                    singleLine = true,
                    isError = showUrlError,
                    supportingText = if (showUrlError) {
                        { Text(text = "请输入 http:// 或 https:// 开头的有效链接") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    )
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = "图片描述（可选）") },
                    placeholder = { Text(text = "留空时使用「图片」") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmedUrl, description) },
                enabled = urlValid
            ) {
                Text(text = "插入")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消")
            }
        }
    )
}

@Composable
private fun EditorPane(
    state: EditorState,
    actions: EditorActions,
    modifier: Modifier = Modifier
) {
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = state.fontSizes.editorSp.sp,
        lineHeight = (state.fontSizes.editorSp * 1.5f).sp,
        color = MaterialTheme.colorScheme.onSurface
    )
    val value = state.textFieldValue
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    // 用 StateFlow 而不是 Compose State 记录视口高度：键盘弹出动画期间尺寸每帧变化，
    // 不触发重组；等动画稳定后再统一把光标滚入视野，避免每帧重启滚动动画造成卡顿。
    val viewportHeightFlow = remember { MutableStateFlow(0) }

    suspend fun scrollCursorIntoView() {
        val layout = layoutResult ?: return
        val viewportHeight = viewportHeightFlow.value
        if (viewportHeight <= 0) return
        val cursorIndex = value.selection.end.coerceIn(0, value.text.length)
        // 文本刚变化时 layoutResult 可能仍是上一帧的布局，先保证偏移量不超过旧布局长度
        if (cursorIndex > layout.layoutInput.text.length) return
        val cursor = layout.getCursorRect(cursorIndex)
        val margin = with(density) { 24.dp.toPx() }
        val current = scrollState.value
        val target = when {
            cursor.bottom + margin > current + viewportHeight ->
                (cursor.bottom + margin - viewportHeight).toInt()
            cursor.top - margin < current ->
                (cursor.top - margin).toInt()
            else -> return
        }
        // 直接滚动（不重启动画），连续输入时不会出现动画互相取消的抖动
        scrollState.scrollTo(target.coerceAtLeast(0))
    }

    // 光标/内容变化：立即把光标滚动到可视区域
    LaunchedEffect(value.selection, value.text, layoutResult) {
        scrollCursorIntoView()
    }

    // 键盘弹出/收起导致的视口高度变化：跟随每一帧尺寸变化直接滚动（不做延迟/动画），
    // 让内容与键盘动画同步上移；避免延迟到键盘结束后一次性跳屏，也避免逐帧重启动画造成卡顿
    val latestValue by rememberUpdatedState(value)
    val latestLayout by rememberUpdatedState(layoutResult)
    LaunchedEffect(Unit) {
        viewportHeightFlow
            .drop(1)
            .collectLatest {
                val layout = latestLayout ?: return@collectLatest
                val vh = viewportHeightFlow.value
                if (vh <= 0) return@collectLatest
                val cursorIndex = latestValue.selection.end.coerceIn(0, latestValue.text.length)
                // 视口变化与文本变化可能同时发生：layout 可能落后于最新文本，避免越界崩溃
                if (cursorIndex > layout.layoutInput.text.length) return@collectLatest
                val cursor = layout.getCursorRect(cursorIndex)
                val margin = with(density) { 24.dp.toPx() }
                val current = scrollState.value
                val target = when {
                    cursor.bottom + margin > current + vh ->
                        (cursor.bottom + margin - vh).toInt()
                    cursor.top - margin < current ->
                        (cursor.top - margin).toInt()
                    else -> return@collectLatest
                }
                scrollState.scrollTo(target.coerceAtLeast(0))
            }
    }

    val highlightBackground = MaterialTheme.colorScheme.primaryContainer
    val highlightForeground = MaterialTheme.colorScheme.onPrimaryContainer
    val visualTransformation = remember(state.highlightKeyword, highlightBackground, highlightForeground) {
        val keyword = state.highlightKeyword
        if (keyword.isNullOrEmpty()) {
            VisualTransformation.None
        } else {
            KeywordHighlightVisualTransformation(
                keyword = keyword,
                background = highlightBackground,
                foreground = highlightForeground
            )
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { viewportHeightFlow.value = it.height }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = actions.onTextChange,
            // 外层自行滚动（而不是依赖输入框内部滚动），这样键盘弹出/收起时能精确把光标滚入可视区域
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            visualTransformation = visualTransformation,
            onTextLayout = { layoutResult = it }
        )
        if (value.text.isEmpty()) {
            Text(
                text = "开始输入 Markdown…",
                style = textStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

/** 编辑区搜索关键字高亮（不改变文本长度，OffsetMapping 保持恒等）。 */
private class KeywordHighlightVisualTransformation(
    private val keyword: String,
    private val background: Color,
    private val foreground: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val matches = findKeywordMatches(text.text, keyword)
        if (matches.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val highlighted = buildAnnotatedString {
            append(text)
            matches.forEach { range ->
                addStyle(
                    SpanStyle(background = background, color = foreground),
                    range.first,
                    range.last + 1
                )
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

@Composable
private fun EditorToolbar(
    actions: List<MarkdownAction>,
    onAction: (MarkdownAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEach { action ->
            IconButton(onClick = { onAction(action) }) {
                if (action.symbol != null) {
                    Text(
                        text = action.symbol,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Icon(
                        imageVector = action.icon(),
                        contentDescription = action.label,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Box(modifier = Modifier.width(8.dp))
    }
}
