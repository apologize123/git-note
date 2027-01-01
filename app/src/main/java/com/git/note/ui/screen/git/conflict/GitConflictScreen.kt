package com.git.note.ui.screen.git.conflict

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.git.note.data.git.GitConflictItem
import com.git.note.data.git.GitConflictKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitConflictScreen(
    state: GitConflictState,
    actions: GitConflictActions
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        actions.onMessageShown()
    }

    if (state.showAbortDialog) {
        AlertDialog(
            onDismissRequest = actions.onAbortDismiss,
            title = { Text("放弃合并") },
            text = { Text("会丢弃本次合并与已做出的选择，工作区恢复到合并前的本地版本。") },
            confirmButton = { TextButton(onClick = actions.onAbortConfirm) { Text("放弃合并") } },
            dismissButton = { TextButton(onClick = actions.onAbortDismiss) { Text("取消") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.title) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.conflicts.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (state.mergeInProgress) {
                                "所有冲突已处理，可以完成合并并推送。"
                            } else {
                                "当前没有待解决的冲突。"
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                Text(
                    text = "共 ${state.conflicts.size} 个冲突。文本冲突可在编辑器中打开、删除冲突标记后点「标记已解决」；二进制与删除/修改冲突只能整文件保留一方。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.conflicts.forEach { conflict ->
                    ConflictCard(
                        conflict = conflict,
                        enabled = !state.busy,
                        actions = actions
                    )
                }
            }

            if (state.mergeInProgress) {
                Button(
                    onClick = actions.onCompleteMerge,
                    enabled = state.canCompleteMerge && !state.busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.canCompleteMerge) "完成合并并推送" else "还有冲突未解决")
                }
                OutlinedButton(
                    onClick = actions.onAbortRequest,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("放弃合并") }
            }
        }
    }
}

@Composable
private fun ConflictCard(
    conflict: GitConflictItem,
    enabled: Boolean,
    actions: GitConflictActions
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = conflict.path, style = MaterialTheme.typography.titleSmall)
            Text(
                text = kindLabel(conflict.kind),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { actions.onKeepLocal(conflict.path) },
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                ) { Text("保留本地") }
                OutlinedButton(
                    onClick = { actions.onKeepRemote(conflict.path) },
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                ) { Text("使用远端") }
            }
            if (conflict.canEditInPlace) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = { actions.onOpenInEditor(conflict.path) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) { Text("在编辑器中打开") }
                    TextButton(
                        onClick = { actions.onMarkResolved(conflict.path) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) { Text("标记已解决") }
                }
            }
        }
    }
}

private fun kindLabel(kind: GitConflictKind): String = when (kind) {
    GitConflictKind.TEXT -> "文本冲突 · 可整文件选边，或编辑后标记已解决"
    GitConflictKind.BINARY -> "二进制冲突 · 只能整文件保留一方"
    GitConflictKind.DELETED_LOCAL -> "本地删除 / 远端修改 · 只能整文件保留一方"
    GitConflictKind.DELETED_REMOTE -> "本地修改 / 远端删除 · 只能整文件保留一方"
}
