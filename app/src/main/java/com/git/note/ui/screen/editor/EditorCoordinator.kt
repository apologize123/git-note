package com.git.note.ui.screen.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.git.note.ui.screen.editor.components.MarkdownAction
import org.koin.androidx.compose.koinViewModel

/**
 * Screen's coordinator which is responsible for handling actions from the UI layer
 * and one-shot actions based on the new UI state
 */
class EditorCoordinator(
    val viewModel: EditorViewModel
) {
    val screenStateFlow = viewModel.stateFlow

    fun onTextChange(value: androidx.compose.ui.text.input.TextFieldValue) = viewModel.onTextChange(value)

    fun onModeChange(mode: EditorMode) = viewModel.onModeChange(mode)

    fun onCycleMode() = viewModel.cycleMode()

    fun onToolbarAction(action: MarkdownAction) = viewModel.onToolbarAction(action)

    fun onImagePicked(uri: android.net.Uri) = viewModel.onImagePicked(uri)

    fun onInsertImageLink(url: String, description: String) = viewModel.insertImageLink(url, description)

    private var exitPending = false

    /** 返回：保存成功后才执行 [onDone] 跳转；失败时留在编辑器并展示错误；重复触发只保存/跳转一次 */
    fun onBack(onDone: () -> Unit) {
        if (exitPending) return
        exitPending = true
        viewModel.saveNow { result ->
            if (result.isSuccess) {
                onDone()
            } else {
                exitPending = false
            }
        }
    }

    fun onSaveNow() = viewModel.saveNow()

    fun onToggleTask(lineIndex: Int) = viewModel.toggleTaskAtLine(lineIndex)

    fun onMessageShown() = viewModel.messageShown()
}

@Composable
fun rememberEditorCoordinator(
    viewModel: EditorViewModel = koinViewModel()
): EditorCoordinator {
    return remember(viewModel) {
        EditorCoordinator(
            viewModel = viewModel
        )
    }
}
