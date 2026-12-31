package com.git.note.ui.screen.notes.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import com.git.note.ui.screen.notes.FolderDialog
import com.git.note.ui.screen.notes.NotesActions

/**
 * 文件夹相关弹窗：新建、重命名、删除确认。
 */
@Composable
fun FolderDialogHost(
    dialog: FolderDialog,
    actions: NotesActions
) {
    when (dialog) {
        is FolderDialog.Create -> FolderNameDialog(
            title = "新建文件夹",
            confirmText = "创建",
            name = dialog.name,
            onNameChange = actions.onDialogInputChange,
            onConfirm = actions.onConfirmDialog,
            onDismiss = actions.onDismissDialog
        )

        is FolderDialog.Rename -> FolderNameDialog(
            title = "重命名文件夹",
            confirmText = "保存",
            name = dialog.name,
            onNameChange = actions.onDialogInputChange,
            onConfirm = actions.onConfirmDialog,
            onDismiss = actions.onDismissDialog
        )

        is FolderDialog.Delete -> AlertDialog(
            onDismissRequest = actions.onDismissDialog,
            title = { Text(text = "删除文件夹") },
            text = {
                Text(text = "确定要删除文件夹「${dialog.target}」吗？文件夹中的笔记也会一并删除，且无法恢复。")
            },
            confirmButton = {
                TextButton(onClick = actions.onConfirmDialog) {
                    Text(
                        text = "删除",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissDialog) {
                    Text(text = "取消")
                }
            }
        )
    }
}

@Composable
private fun FolderNameDialog(
    title: String,
    confirmText: String,
    name: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                singleLine = true,
                label = { Text(text = "文件夹名称") },
                placeholder = { Text(text = "例如：工作") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConfirm() }),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = name.isNotBlank()
            ) {
                Text(text = confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消")
            }
        }
    )
}
