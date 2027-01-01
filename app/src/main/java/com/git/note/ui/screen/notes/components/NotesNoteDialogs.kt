package com.git.note.ui.screen.notes.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.git.note.data.Note
import com.git.note.data.NoteFolder
import com.git.note.data.NoteTitle
import com.git.note.ui.screen.notes.NoteDialog
import com.git.note.ui.screen.notes.NotesActions

/**
 * 笔记长按操作面板（底部弹窗）：置顶 / 重命名 / 移动 / 删除。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteActionSheet(
    note: Note,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
        ) {
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = note.folder ?: "未分类",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            NoteActionRow(
                icon = Icons.Default.PushPin,
                label = if (note.isPinned) "取消置顶" else "置顶",
                onClick = onTogglePin
            )
            NoteActionRow(
                icon = Icons.Default.Edit,
                label = "重命名",
                onClick = onRename
            )
            NoteActionRow(
                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                label = "移动",
                onClick = onMove
            )
            NoteActionRow(
                icon = Icons.Default.Delete,
                label = "删除",
                tint = MaterialTheme.colorScheme.error,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun NoteActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.width(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint
        )
    }
}

/**
 * 笔记长按菜单触发的弹窗：重命名、移动、删除确认。
 */
@Composable
fun NoteDialogHost(
    dialog: NoteDialog,
    folders: List<NoteFolder>,
    actions: NotesActions
) {
    when (dialog) {
        is NoteDialog.Rename -> RenameNoteDialog(dialog = dialog, actions = actions)
        is NoteDialog.Move -> MoveNoteDialog(dialog = dialog, folders = folders, actions = actions)
        is NoteDialog.Delete -> DeleteNoteDialog(dialog = dialog, actions = actions)
    }
}

@Composable
private fun RenameNoteDialog(
    dialog: NoteDialog.Rename,
    actions: NotesActions
) {
    val sanitized = NoteTitle.sanitize(dialog.name)
    val validationError = if (sanitized.isEmpty()) "笔记名称不能为空" else null
    val unchanged = sanitized == dialog.currentTitle
    AlertDialog(
        onDismissRequest = actions.onDismissNoteDialog,
        title = { Text(text = "重命名笔记") },
        text = {
            OutlinedTextField(
                value = dialog.name,
                onValueChange = actions.onNoteDialogInputChange,
                singleLine = true,
                label = { Text(text = "笔记名称") },
                placeholder = { Text(text = "输入新的笔记名称") },
                isError = validationError != null,
                supportingText = {
                    Text(
                        text = validationError
                            ?: "将同时更新文件名和正文标题（最多 ${NoteTitle.MAX_LENGTH} 个字符）"
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (validationError == null && !unchanged) actions.onConfirmNoteDialog()
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = actions.onConfirmNoteDialog,
                enabled = validationError == null && !unchanged
            ) {
                Text(text = "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissNoteDialog) {
                Text(text = "取消")
            }
        }
    )
}

@Composable
private fun MoveNoteDialog(
    dialog: NoteDialog.Move,
    folders: List<NoteFolder>,
    actions: NotesActions
) {
    AlertDialog(
        onDismissRequest = actions.onDismissNoteDialog,
        title = { Text(text = "移动笔记") },
        text = {
            Column {
                Text(
                    text = "将「${dialog.title}」移动到：",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    MoveTargetRow(
                        label = "根目录（未分类）",
                        selected = dialog.targetFolder == null,
                        onClick = { actions.onNoteDialogTargetFolderChange(null) }
                    )
                    folders.forEach { folder ->
                        MoveTargetRow(
                            label = folder.name,
                            selected = dialog.targetFolder == folder.name,
                            onClick = { actions.onNoteDialogTargetFolderChange(folder.name) }
                        )
                    }
                    if (folders.isEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "还没有其他文件夹，可在左侧抽屉新建文件夹",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = actions.onConfirmNoteDialog,
                enabled = dialog.targetFolder != dialog.currentFolder
            ) {
                Text(text = "移动")
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissNoteDialog) {
                Text(text = "取消")
            }
        }
    )
}

@Composable
private fun MoveTargetRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun DeleteNoteDialog(
    dialog: NoteDialog.Delete,
    actions: NotesActions
) {
    AlertDialog(
        onDismissRequest = actions.onDismissNoteDialog,
        title = { Text(text = "删除笔记") },
        text = {
            Text(text = "确定要删除笔记「${dialog.title}」吗？删除后无法恢复。")
        },
        confirmButton = {
            TextButton(onClick = actions.onConfirmNoteDialog) {
                Text(
                    text = "删除",
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissNoteDialog) {
                Text(text = "取消")
            }
        }
    )
}
