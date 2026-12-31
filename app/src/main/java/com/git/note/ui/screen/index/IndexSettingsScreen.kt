package com.git.note.ui.screen.index

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.git.note.data.AutoRebuildTiming
import com.git.note.data.IndexStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndexSettingsScreen(
    state: IndexSettingsState,
    actions: IndexSettingsActions
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var timingMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        actions.onMessageShown()
    }

    if (state.isConfirmDialogVisible) {
        AlertDialog(
            onDismissRequest = actions.onDismissRebuildConfirm,
            title = { Text(text = "重建全文索引") },
            text = {
                Text(text = "将重新扫描全部笔记并重建搜索索引，期间可能短暂占用文件同步锁；笔记内容不会受影响。")
            },
            confirmButton = {
                TextButton(onClick = actions.onConfirmRebuild) {
                    Text(text = "开始重建")
                }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissRebuildConfirm) {
                    Text(text = "取消")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = state.title) },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            IndexStatusCard(status = state.status)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "自动重建索引",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "在设定时机自动全量重建索引；增量更新始终生效",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.settings.autoRebuildEnabled,
                            onCheckedChange = actions.onAutoRebuildEnabledChange
                        )
                    }
                    if (state.settings.autoRebuildEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "自动重建时机",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { timingMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.settings.autoRebuildTiming.label,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "选择自动重建时机"
                                )
                            }
                            DropdownMenu(
                                expanded = timingMenuExpanded,
                                onDismissRequest = { timingMenuExpanded = false }
                            ) {
                                AutoRebuildTiming.entries.forEach { timing ->
                                    DropdownMenuItem(
                                        text = { Text(text = timing.label) },
                                        onClick = {
                                            actions.onAutoRebuildTimingChange(timing)
                                            timingMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.settings.autoRebuildTiming.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "已关闭自动全量重建：笔记保存/重命名/Git 同步仍会增量更新索引；需要全量刷新时请使用下方手动重建。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "手动重建",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "清空现有索引并重新扫描全部 .md 笔记，适合索引异常、导入笔记后手动刷新。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = actions.onRequestRebuild,
                        enabled = !state.status.isRebuilding,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.status.isRebuilding) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(text = "正在重建索引…")
                        } else {
                            Text(text = "立即重建索引")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndexStatusCard(status: IndexStatus) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "索引状态",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusLine("索引状态", statusText(status), highlight = status.isStale || status.lastError != null)
            StatusLine("已索引笔记", "${status.indexedCount} 篇")
            StatusLine("磁盘笔记", "${status.diskCount} 篇")
            StatusLine("上次重建", formatTimestamp(status.lastRebuiltAt))
            if (status.lastError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "最近错误：${status.lastError}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlight) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun statusText(status: IndexStatus): String = when {
    status.isRebuilding -> "正在重建索引…"
    status.lastError != null -> "上次重建失败"
    status.isStale -> "索引与磁盘不一致，建议重建"
    else -> "正常"
}

private fun formatTimestamp(timestamp: Long?): String {
    if (timestamp == null) return "尚未重建"
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    return formatter.format(Date(timestamp))
}
