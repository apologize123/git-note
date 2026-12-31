package com.git.note.ui.screen.behavior

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.git.note.data.EditorSettings
import com.git.note.data.sync.SyncScheduleSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BehaviorSettingsScreen(
    state: BehaviorSettingsState,
    actions: BehaviorSettingsActions
) {
    var delayMenuExpanded by remember { mutableStateOf(false) }
    var intervalMenuExpanded by remember { mutableStateOf(false) }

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
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SwitchRow(
                        title = "自动保存",
                        subtitle = "输入停顿后自动保存当前笔记",
                        checked = state.autoSaveEnabled,
                        onCheckedChange = actions.onAutoSaveEnabledChange
                    )
                    if (state.autoSaveEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "保存延迟",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { delayMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = formatDelayLabel(state.autoSaveDelayMs),
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "选择保存延迟"
                                )
                            }
                            DropdownMenu(
                                expanded = delayMenuExpanded,
                                onDismissRequest = { delayMenuExpanded = false }
                            ) {
                                EditorSettings.AUTO_SAVE_DELAY_OPTIONS_MS.forEach { delayMs ->
                                    DropdownMenuItem(
                                        text = { Text(formatDelayLabel(delayMs)) },
                                        onClick = {
                                            actions.onAutoSaveDelayChange(delayMs)
                                            delayMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "已关闭自动保存：返回上一页、切到后台或手动保存时仍会保存，不会丢失内容。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SwitchRow(
                        title = "后台定时同步",
                        subtitle = "按设定间隔在后台检查并同步 Git 仓库",
                        checked = state.syncSchedule.enabled,
                        onCheckedChange = actions.onBackgroundSyncEnabledChange
                    )
                    if (state.syncSchedule.enabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "同步间隔",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { intervalMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = formatIntervalLabel(state.syncSchedule.intervalMinutes),
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "选择同步间隔"
                                )
                            }
                            DropdownMenu(
                                expanded = intervalMenuExpanded,
                                onDismissRequest = { intervalMenuExpanded = false }
                            ) {
                                SyncScheduleSettings.INTERVAL_OPTIONS_MINUTES.forEach { minutes ->
                                    DropdownMenuItem(
                                        text = { Text(formatIntervalLabel(minutes)) },
                                        onClick = {
                                            actions.onSyncIntervalChange(minutes)
                                            intervalMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    }
                    SwitchRow(
                        title = "仅 Wi-Fi 同步",
                        subtitle = "开启后移动网络下不执行后台同步",
                        checked = state.syncSchedule.wifiOnly,
                        enabled = state.syncSchedule.enabled,
                        onCheckedChange = actions.onWifiOnlyChange
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "说明：需要先在「Git 同步」中配置仓库；存在未解决冲突或等待选择「采用远端 / 以本地为准」时会跳过定时同步。保存后自动同步可在「Git 同步」中开关。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

private fun formatDelayLabel(delayMs: Long): String {
    val seconds = delayMs / 1000
    val millis = delayMs % 1000
    return if (millis == 0L) "${seconds} 秒" else "$seconds.${millis / 100} 秒"
}

private fun formatIntervalLabel(minutes: Long): String = when {
    minutes < 60 -> "每 $minutes 分钟"
    minutes % 60 == 0L -> "每 ${minutes / 60} 小时"
    else -> "每 $minutes 分钟"
}

@Composable
@Preview(name = "BehaviorSettings")
private fun BehaviorSettingsScreenPreview() {
    BehaviorSettingsScreen(
        state = BehaviorSettingsState(),
        actions = BehaviorSettingsActions()
    )
}
