package com.git.note.ui.screen.editor

import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.EditorPreferences
import com.git.note.data.EditorSettings
import com.git.note.data.NoteImageStore
import com.git.note.data.NoteRepository
import com.git.note.data.NoteTitle
import com.git.note.data.findKeywordMatches
import com.git.note.ui.screen.editor.components.MarkdownAction
import com.git.note.ui.screen.editor.components.applyMarkdownAction
import com.git.note.ui.screen.editor.components.handleListContinuation
import com.git.note.ui.screen.editor.components.insertImageLinkMarkdown
import com.git.note.ui.screen.editor.components.insertImageMarkdown
import com.git.note.ui.screen.editor.components.isValidImageLink
import com.git.note.ui.screen.editor.components.resolveToolbarOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class EditorViewModel(
    savedStateHandle: SavedStateHandle,
    val router: EditorDestination,
    private val noteRepository: NoteRepository,
    private val imageStore: NoteImageStore,
    private val editorPreferences: EditorPreferences
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<EditorState> = MutableStateFlow(
        EditorState(
            relativePath = router.relativePath,
            title = router.relativePath
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .removeSuffix(".md"),
            // 新建笔记直接以「编辑」模式打开；否则恢复上次保存的模式
            mode = if (router.startInEdit) EditorMode.EDIT else parseMode(editorPreferences.getEditorMode()),
            toolbarActions = visibleToolbarActions(editorPreferences.settings.value),
            fontSizes = editorPreferences.settings.value.fontSizes,
            highlightKeyword = router.highlightKeyword?.trim()?.takeIf { it.isNotEmpty() }
        )
    )

    val stateFlow: StateFlow<EditorState> = _stateFlow.asStateFlow()

    private var autoSaveJob: Job? = null

    /** 串行化保存：自动保存、返回保存与 ON_STOP 保存不能并发交叉执行。 */
    private val saveMutex = Mutex()

    init {
        loadNote()
        observeSettings()
    }

    /** 监听设置页的编辑器配置：工具栏顺序/显示内容、编辑器与预览字体大小、自动保存策略 */
    private fun observeSettings() {
        viewModelScope.launch {
            editorPreferences.settings.collect { settings ->
                if (!settings.autoSaveEnabled) autoSaveJob?.cancel()
                _stateFlow.update {
                    it.copy(
                        toolbarActions = visibleToolbarActions(settings),
                        fontSizes = settings.fontSizes
                    )
                }
            }
        }
    }

    private fun visibleToolbarActions(settings: EditorSettings): List<MarkdownAction> =
        resolveToolbarOrder(settings.toolbarOrder).filter { it.name !in settings.hiddenToolbarActions }

    private fun parseMode(value: String?): EditorMode =
        EditorMode.entries.firstOrNull { it.name == value } ?: EditorMode.EDIT

    private fun loadNote() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(isLoading = true) }
            val result = noteRepository.readNote(router.relativePath)
            val content = result.getOrElse { error ->
                _stateFlow.update {
                    it.copy(isLoading = false, message = error.message ?: "读取笔记失败")
                }
                return@launch
            }
            val derivedTitle = NoteTitle.fromMarkdown(content)
            val keyword = _stateFlow.value.highlightKeyword
            val firstMatch = keyword?.let { findKeywordMatches(content, it).firstOrNull() }
            val initialSelection = if (firstMatch != null) {
                // 光标折叠到第一处命中开头：既避免整段选区遮盖高亮，也让编辑区滚动定位到该行
                TextRange(firstMatch.first)
            } else {
                TextRange(content.length)
            }
            // 已有笔记打开时，若文件名与内容推导出的标题不一致则同步重命名；
            // 解决冲突时编辑的是 Git 索引中的原路径文件，绝不能改名。
            // 改名完成后才结束 loading 开放编辑，避免用户首次保存仍使用旧路径。
            var relativePath = router.relativePath
            var renameError: String? = null
            if (!router.preserveFileName && fileNameOf(relativePath) != derivedTitle) {
                noteRepository.renameNoteByTitle(relativePath, derivedTitle)
                    .onSuccess { relativePath = it }
                    .onFailure { error ->
                        renameError = error.message ?: "重命名笔记失败"
                    }
            }
            _stateFlow.update {
                it.copy(
                    relativePath = relativePath,
                    textFieldValue = TextFieldValue(content, initialSelection),
                    isLoading = false,
                    isDirty = false,
                    title = derivedTitle,
                    message = renameError,
                )
            }
        }
    }

    private fun fileNameOf(relativePath: String): String =
        relativePath.substringAfterLast('/').substringAfterLast('\\').removeSuffix(".md")

    /** 来自输入框的文本变化：先处理列表自动续行，再更新状态。 */
    fun onTextChange(value: TextFieldValue) {
        val previous = _stateFlow.value.textFieldValue
        val adjusted = handleListContinuation(previous, value) ?: value
        updateText(adjusted)
    }

    fun onToolbarAction(action: MarkdownAction) {
        updateText(applyMarkdownAction(_stateFlow.value.textFieldValue, action))
    }

    /** 从本机选择图片后调用：把图片复制到私有目录，并在光标处插入 Markdown 图片引用。 */
    fun onImagePicked(uri: Uri) {
        viewModelScope.launch {
            imageStore.importImage(uri)
                .onSuccess { relativePath ->
                    updateText(insertImageMarkdown(_stateFlow.value.textFieldValue, relativePath))
                }
                .onFailure { error ->
                    _stateFlow.update { it.copy(message = error.message ?: "添加图片失败") }
                }
        }
    }

    /** 插入网络图片：校验链接后在光标处写入 `![描述](url)`。 */
    fun insertImageLink(url: String, description: String) {
        if (!isValidImageLink(url)) {
            _stateFlow.update { it.copy(message = "请输入以 http:// 或 https:// 开头的图片链接") }
            return
        }
        updateText(insertImageLinkMarkdown(_stateFlow.value.textFieldValue, url, description))
    }

    private fun updateText(value: TextFieldValue) {
        val contentChanged = value.text != _stateFlow.value.textFieldValue.text
        // 标题随内容实时更新：优先一级标题，其次第一段正文（超长会截断）
        val derivedTitle = if (contentChanged) NoteTitle.fromMarkdown(value.text) else _stateFlow.value.title
        _stateFlow.update { state ->
            state.copy(
                textFieldValue = value,
                title = derivedTitle,
                isDirty = state.isDirty || contentChanged
            )
        }
        if (contentChanged) scheduleAutoSave()
    }

    /** 预览中点击任务列表复选框：切换对应行任务标记的完成状态，并触发自动保存。 */
    fun toggleTaskAtLine(lineIndex: Int) {
        val current = _stateFlow.value.textFieldValue
        val text = current.text
        var lineStart = 0
        var line = 0
        while (line < lineIndex) {
            val next = text.indexOf('\n', lineStart)
            if (next < 0) return
            lineStart = next + 1
            line++
        }
        val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
        val lineText = text.substring(lineStart, lineEnd)
        val match = TASK_LINE_REGEX.find(lineText) ?: return
        val prefix = match.groupValues[1].let { if (it.endsWith(" ")) it else "$it " }
        val checked = match.groupValues[2].isNotEmpty()
        val replacement = "$prefix[${if (checked) " " else "x"}]"
        val matchStart = lineStart + match.range.first
        val matchEnd = lineStart + match.range.last + 1
        val newText = text.replaceRange(matchStart, matchEnd, replacement)
        val delta = newText.length - text.length
        fun shift(pos: Int): Int = when {
            pos <= matchStart -> pos
            pos >= matchEnd -> pos + delta
            else -> matchStart + replacement.length
        }
        val selection = current.selection
        val newSelection = TextRange(
            shift(selection.start).coerceIn(0, newText.length),
            shift(selection.end).coerceIn(0, newText.length)
        )
        updateText(current.copy(text = newText, selection = newSelection))
    }

    fun onModeChange(mode: EditorMode) {
        if (_stateFlow.value.mode == mode) return
        editorPreferences.setEditorMode(mode.name)
        _stateFlow.update { it.copy(mode = mode) }
    }

    /** 循环切换模式：编辑 → 所见所得 → 预览 → 编辑 */
    fun cycleMode() {
        val modes = EditorMode.entries
        val next = modes[(modes.indexOf(_stateFlow.value.mode) + 1) % modes.size]
        onModeChange(next)
    }

    /** 输入停顿后自动保存；可在设置中关闭或调整延迟（关闭后仍会在返回/切后台时保存）。 */
    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        val settings = editorPreferences.settings.value
        if (!settings.autoSaveEnabled) return
        autoSaveJob = viewModelScope.launch {
            delay(settings.autoSaveDelayMs)
            if (editorPreferences.settings.value.autoSaveEnabled) saveContent()
        }
    }

    /** 立即保存全部未保存内容；[onSaved] 在串行化保存完成后回调（没有修改时也会成功回调）。 */
    fun saveNow(onSaved: (Result<Unit>) -> Unit = {}) {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            onSaved(saveContent())
        }
    }

    /**
     * 将当前内容原子写入文件，并按内容推导的标题重命名 .md 文件。
     * 使用 [saveMutex] 串行化并发保存；使用 [NonCancellable] 保证即使页面销毁也不会中途取消写入。
     */
    private suspend fun saveContent(): Result<Unit> = saveMutex.withLock {
        val snapshot = _stateFlow.value
        if (!snapshot.isDirty) return@withLock Result.success(Unit)
        val content = snapshot.textFieldValue.text
        val desiredTitle = NoteTitle.fromMarkdown(content)
        _stateFlow.update { it.copy(isSaving = true) }

        val result = try {
            withContext(NonCancellable + Dispatchers.IO) {
                noteRepository.saveNoteWithTitle(
                    relativePath = snapshot.relativePath,
                    content = content,
                    title = desiredTitle,
                    autoRename = !router.preserveFileName,
                )
            }
        } catch (e: CancellationException) {
            _stateFlow.update { it.copy(isSaving = false) }
            throw e
        } catch (e: Exception) {
            _stateFlow.update {
                it.copy(isSaving = false, message = e.message ?: "保存失败")
            }
            return@withLock Result.failure(e)
        }

        result.fold(
            onSuccess = { saved ->
                _stateFlow.update { state ->
                    // 保存期间用户可能继续输入，内容不一致时仍视为未保存，且不用旧标题覆盖新标题
                    val stale = state.textFieldValue.text != content
                    state.copy(
                        relativePath = saved.relativePath,
                        title = if (stale) state.title else desiredTitle,
                        isSaving = false,
                        isDirty = stale,
                        message = saved.warning,
                    )
                }
                Result.success(Unit)
            },
            onFailure = { error ->
                _stateFlow.update {
                    it.copy(isSaving = false, message = error.message ?: "保存失败")
                }
                Result.failure(error)
            },
        )
    }

    fun messageShown() {
        _stateFlow.update { it.copy(message = null) }
    }

    private companion object {
        val TASK_LINE_REGEX = Regex("^(\\s*[-*+]\\s*)\\[\\s*([xX]?)\\s*\\]")
    }
}
