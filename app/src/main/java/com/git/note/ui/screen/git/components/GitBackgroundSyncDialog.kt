package com.git.note.ui.screen.git.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.git.note.data.sync.SyncScheduleSettings
import com.git.note.ui.screen.git.settings.GitSettingsActions
import com.git.note.ui.screen.git.settings.GitSettingsState

/** Git 同步页右上角设置按钮打开的「后台同步规则」弹窗。 */
@Composable
fun GitBackgroundSyncDialog(
    state: GitSettingsState,
    actions: GitSettingsActions,
    onDismiss: () -> Unit
) {
    var intervalMenuExpanded by remember { mutableStateOf(false) }
    val schedule = state.syncSchedule

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "后台同步规则") },
        text = {
            Column {
                SwitchRow(
                    title = "后台定时同步",
                    subtitle = "按设定间隔在后台检查并同步 Git 仓库",
                    checked = schedule.enabled,
                    onCheckedChange = actions.onBackgroundSyncEnabledChange
                )
                if (schedule.enabled) {
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        OutlinedButton(
                            onClick = { intervalMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "同步间隔：${formatSyncIntervalLabel(schedule.intervalMinutes)}",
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
                                    text = { Text(formatSyncIntervalLabel(minutes)) },
                                    onClick = {
                                        actions.onSyncIntervalChange(minutes)
                                        intervalMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    SwitchRow(
                        title = "仅 Wi-Fi 同步",
                        subtitle = "开启后移动网络下不执行后台同步",
                        checked = schedule.wifiOnly,
                        enabled = schedule.enabled,
                        onCheckedChange = actions.onWifiOnlyChange
                    )
                }
                Text(
                    text = "存在未解决冲突或等待选择保留哪一方时，会跳过后台定时同步。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
                Text(
                    text = "修改后立即生效，无需额外保存。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "完成")
            }
        }
    )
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
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

internal fun formatSyncIntervalLabel(minutes: Long): String = when {
    minutes < 60 -> "每 $minutes 分钟"
    minutes % 60 == 0L -> "每 ${minutes / 60} 小时"
    else -> "每 $minutes 分钟"
}
