package com.git.note.ui.screen.git.conflict

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

    state.pendingSide?.let { pending ->
        SideConfirmDialog(pending = pending, actions = actions)
    }

    if (state.showAbortDialog) {
        AlertDialog(
            onDismissRequest = actions.onAbortDismiss,
            title = { Text("放弃合并？") },
            text = {
                Text("将中止本次合并并恢复到合并前的本地状态，已经做过的冲突处理不会保留。")
            },
            confirmButton = {
                TextButton(onClick = actions.onAbortConfirm) {
                    Text("放弃合并", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = actions.onAbortDismiss) { Text("继续解决") }
            }
        )
    }

    val remaining = state.conflicts.size
    val resolved = (state.totalConflicts - remaining).coerceAtLeast(0)
    val showBottomBar = remaining > 0 || state.mergeInProgress

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = state.title)
                        if (state.mergeInProgress || state.totalConflicts > 0) {
                            Text(
                                text = "已解决 $resolved / ${maxOf(state.totalConflicts, remaining)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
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
        bottomBar = {
            if (showBottomBar) {
                ConflictBottomBar(state = state, actions = actions)
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        when {
            state.loading && state.conflicts.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "正在读取冲突文件…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            state.conflicts.isEmpty() -> EmptyConflictState(
                state = state,
                actions = actions,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp)
            )

            else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
            ) {
                ConflictSummaryCard(
                    remaining = remaining,
                    total = maxOf(state.totalConflicts, remaining),
                    modifier = Modifier.padding(top = 8.dp)
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = state.conflicts, key = { it.path }) { conflict ->
                        ConflictCard(
                            conflict = conflict,
                            busy = state.busy,
                            active = state.activeConflictPath == conflict.path,
                            actions = actions
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ConflictSummaryCard(
    remaining: Int,
    total: Int,
    modifier: Modifier = Modifier
) {
    val resolved = (total - remaining).coerceAtLeast(0)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "剩余 $remaining 个冲突",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (remaining > 0) {
                    "逐个处理冲突文件后再完成合并并推送（已解决 $resolved / $total）"
                } else {
                    "所有冲突已处理，请点击下方「完成合并并推送」"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun ConflictCard(
    conflict: GitConflictItem,
    busy: Boolean,
    active: Boolean,
    actions: GitConflictActions
) {
    val style = conflictKindStyle(conflict.kind)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = style.container,
                    contentColor = style.content,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "冲突文件",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = conflict.path,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = conflictKindDescription(conflict.kind),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (active) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "正在处理…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (conflict.kind == GitConflictKind.TEXT) {
                Button(
                    onClick = { actions.onOpenInEditor(conflict.path) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("在编辑器中打开")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { actions.onMarkResolved(conflict.path) },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("标记为已解决", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { actions.onKeepLocal(conflict.path) },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("保留本地", maxLines = 1)
                    }
                }
                TextButton(
                    onClick = { actions.onKeepRemote(conflict.path) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("使用远端版本")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { actions.onKeepLocal(conflict.path) },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("保留本地", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { actions.onKeepRemote(conflict.path) },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("使用远端版本", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConflictBottomBar(
    state: GitConflictState,
    actions: GitConflictActions
) {
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val remaining = state.conflicts.size
            Text(
                text = when {
                    remaining > 0 -> "剩余 $remaining 个冲突，全部解决后才能完成合并"
                    else -> "所有冲突已解决，可以完成合并并推送"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = actions.onAbortRequest,
                    enabled = !state.busy && state.mergeInProgress,
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isAborting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("放弃合并")
                }
                Button(
                    onClick = actions.onCompleteMerge,
                    enabled = state.canCompleteMerge && remaining == 0 && !state.busy,
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isCompleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (state.isCompleting) "正在推送…" else "完成合并并推送", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EmptyConflictState(
    state: GitConflictState,
    actions: GitConflictActions,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (state.mergeInProgress) Icons.Default.Warning else Icons.Default.CheckCircle,
            contentDescription = null,
            tint = if (state.mergeInProgress) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (state.mergeInProgress) "所有冲突已解决" else "没有需要解决的冲突",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (state.mergeInProgress) {
                "可以完成合并并推送，或放弃本次合并恢复到合并前状态。"
            } else {
                "当前没有未处理的冲突文件，可以返回 Git 设置查看同步状态。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        if (state.mergeInProgress) {
            Button(
                onClick = actions.onCompleteMerge,
                enabled = state.canCompleteMerge && !state.busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isCompleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (state.isCompleting) "正在推送…" else "完成合并并推送")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = actions.onAbortRequest,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text("放弃合并") }
        } else {
            Button(
                onClick = actions.onBack,
                modifier = Modifier.fillMaxWidth()
            ) { Text("返回 Git 设置") }
        }
    }
}

@Composable
private fun SideConfirmDialog(
    pending: PendingConflictSide,
    actions: GitConflictActions
) {
    val keepLocal = pending.keepLocal
    val title = if (keepLocal) "保留本地版本？" else "使用远端版本？"
    val body = buildString {
        append(pending.path)
        append("\n\n")
        when (pending.kind) {
            GitConflictKind.TEXT -> append(
                "将用所选版本整体覆盖当前冲突文件，你尚未保存的手动合并内容会丢失。"
            )
            GitConflictKind.BINARY -> append(
                "二进制文件无法手动合并，将整体保留所选版本，另一方的修改会被覆盖且无法恢复。"
            )
            GitConflictKind.DELETED_LOCAL -> append(
                if (keepLocal) {
                    "本地已删除该文件而远端有修改。保留本地将保持删除，远端对此文件的修改会丢失。"
                } else {
                    "本地已删除该文件而远端有修改。使用远端将恢复并保留远端的文件版本。"
                }
            )
            GitConflictKind.DELETED_REMOTE -> append(
                if (keepLocal) {
                    "远端已删除该文件而本地有修改。保留本地将恢复并保留本地的文件版本。"
                } else {
                    "远端已删除该文件而本地有修改。使用远端将保持删除，本地对此文件的修改会丢失。"
                }
            )
        }
    }
    AlertDialog(
        onDismissRequest = actions.onDismissSide,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = actions.onConfirmSide) {
                Text(
                    text = if (keepLocal) "保留本地" else "使用远端版本",
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissSide) { Text("取消") }
        }
    )
}

private data class ConflictKindStyle(
    val label: String,
    val icon: ImageVector,
    val container: Color,
    val content: Color
)

@Composable
private fun conflictKindStyle(kind: GitConflictKind): ConflictKindStyle {
    val colors = MaterialTheme.colorScheme
    return when (kind) {
        GitConflictKind.TEXT -> ConflictKindStyle(
            label = "文本冲突",
            icon = Icons.Default.Description,
            container = colors.secondaryContainer,
            content = colors.onSecondaryContainer
        )
        GitConflictKind.BINARY -> ConflictKindStyle(
            label = "二进制冲突",
            icon = Icons.Default.Image,
            container = colors.tertiaryContainer,
            content = colors.onTertiaryContainer
        )
        GitConflictKind.DELETED_LOCAL -> ConflictKindStyle(
            label = "本地删除",
            icon = Icons.Default.Warning,
            container = colors.errorContainer,
            content = colors.onErrorContainer
        )
        GitConflictKind.DELETED_REMOTE -> ConflictKindStyle(
            label = "远端删除",
            icon = Icons.Default.Warning,
            container = colors.errorContainer,
            content = colors.onErrorContainer
        )
    }
}

private fun conflictKindDescription(kind: GitConflictKind): String = when (kind) {
    GitConflictKind.TEXT -> "文件内容存在冲突标记，建议打开编辑，删除冲突标记并保存后再标记为已解决。"
    GitConflictKind.BINARY -> "图片或二进制文件无法自动合并，需要选择保留本地或使用远端版本。"
    GitConflictKind.DELETED_LOCAL -> "本地删除了该文件，远端有修改。请选择保持删除或恢复远端文件。"
    GitConflictKind.DELETED_REMOTE -> "远端删除了该文件，本地有修改。请选择恢复本地文件或保持删除。"
}
