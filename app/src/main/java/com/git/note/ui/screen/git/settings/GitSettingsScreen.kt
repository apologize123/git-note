package com.git.note.ui.screen.git.settings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncDisabled
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.git.note.data.git.GitAuthType
import com.git.note.data.git.GitSyncManager
import com.git.note.data.git.GitSyncPhase
import com.git.note.data.git.GitSyncStatus
import com.git.note.data.sync.SyncScheduleSettings
import com.git.note.ui.screen.git.components.GitBackgroundSyncDialog
import com.git.note.ui.screen.git.components.formatSyncIntervalLabel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitSettingsScreen(
    state: GitSettingsState,
    actions: GitSettingsActions
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showBackgroundSyncDialog by remember { mutableStateOf(false) }
    val syncing = state.busy || state.status.phase == GitSyncPhase.SYNCING

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        actions.onMessageShown()
    }

    when (state.dialog) {
        GitSettingsDialog.Disconnect -> ConfirmDialog(
            title = "断开 Git 同步",
            body = "会移除远程配置与 .git 目录，本地笔记保留。",
            confirmLabel = "断开同步",
            destructive = true,
            onConfirm = actions.onDisconnectConfirm,
            onDismiss = actions.onDialogDismiss,
        )
        GitSettingsDialog.AdoptRemote -> ConfirmDialog(
            title = "采用远端版本",
            body = "本地尚未同步的笔记将被远端内容覆盖，且无法从本机恢复。",
            confirmLabel = "采用远端版本",
            destructive = true,
            onConfirm = actions.onAdoptRemoteConfirm,
            onDismiss = actions.onDialogDismiss,
        )
        GitSettingsDialog.AdoptLocal -> ConfirmDialog(
            title = "以本地为准（强制推送）",
            body = "将强制用本地笔记覆盖远端分支历史，其他设备上未拉取的提交会丢失，且无法恢复。",
            confirmLabel = "以本地为准",
            destructive = true,
            onConfirm = actions.onAdoptLocalConfirm,
            onDismiss = actions.onDialogDismiss,
        )
        null -> Unit
    }

    if (showBackgroundSyncDialog) {
        GitBackgroundSyncDialog(
            state = state,
            actions = actions,
            onDismiss = { showBackgroundSyncDialog = false }
        )
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(text = state.title)
                            if (state.status.configured) {
                                Text(
                                    text = "${state.status.branch} · ${shortStatusText(state.status)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                if (syncing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SyncStatusCard(
                state = state,
                actions = actions,
                onOpenBackgroundSync = { showBackgroundSyncDialog = true }
            )
//            BackgroundSyncCard(
//                schedule = state.syncSchedule,
//                onClick = { showBackgroundSyncDialog = true }
//            )
//            DangerZoneCard(
//                enabled = !state.busy,
//                onDisconnectRequest = actions.onDisconnectRequest
//            )
        }
    }
}

@Composable
private fun SyncStatusCard(
    state: GitSettingsState,
    actions: GitSettingsActions,
    onOpenBackgroundSync: () -> Unit
) {
    val sync = state.status
    val phase = effectiveSyncPhase(sync)
    val visual = syncStatusVisual(sync)
    val syncing = state.busy || phase == GitSyncPhase.SYNCING
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = visual.container),
        border = BorderStroke(1.5.dp, visual.content.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = visual.content.copy(alpha = 0.14f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = visual.icon,
                            contentDescription = null,
                            tint = visual.content,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = visual.content
                    ) {
                        Text(
                            text = visual.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = visual.container,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    visual.subtitle?.let { subtitle ->
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = visual.content.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenBackgroundSync,
                    enabled = !state.busy
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "后台同步规则设置",
                        tint = visual.content
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = null,
                    tint = visual.content.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "后台同步：${backgroundSyncBrief(state.syncSchedule)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = visual.content.copy(alpha = 0.85f)
                )
            }
            StatusInfoLine(
                icon = Icons.AutoMirrored.Filled.CallSplit,
                text = "分支 · ${sync.branch}",
                maxLines = 1
            )
            if (sync.remoteUrl.isNotBlank()) {
                StatusInfoLine(
                    icon = Icons.Default.Link,
                    text = "地址 · ${sync.remoteUrl}",
                    maxLines = 2
                )
            }
            val account = when (sync.authType) {
                GitAuthType.BASIC -> sync.username.ifBlank { "账号密码" }
                GitAuthType.TOKEN -> "访问令牌"
            }
            StatusInfoLine(
                icon = Icons.Default.Person,
                text = "账号 · $account",
                maxLines = 1
            )
            sync.lastSyncAt?.let { at ->
                StatusInfoLine(
                    icon = Icons.Default.Schedule,
                    text = "上次同步 · " + formatSyncTime(at) +
                        (sync.lastMessage?.let { " · $it" } ?: ""),
                    maxLines = 3
                )
            }
            if (sync.hasCustomCertificate) {
                StatusInfoLine(
                    icon = Icons.Default.Lock,
                    text = "自签证书 · 已配置",
                    maxLines = 1
                )
            }
            sync.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            when (phase) {
                GitSyncPhase.NOT_CONFIGURED -> {
                    Button(
                        onClick = actions.onEditConfig,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("连接 Git 仓库") }
                }

                GitSyncPhase.CONFLICT -> {
                    Button(
                        onClick = actions.onOpenConflicts,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("解决冲突（${sync.conflictCount}）")
                    }
                }

                GitSyncPhase.UNRELATED_HISTORIES -> {
                    Text(
                        text = "本地与远端提交历史无关，请选择保留哪一方：",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = actions.onAdoptRemoteRequest,
                            enabled = !state.busy,
                            modifier = Modifier.weight(1f)
                        ) { Text("采用远端版本") }
                        OutlinedButton(
                            onClick = actions.onAdoptLocalRequest,
                            enabled = !state.busy,
                            modifier = Modifier.weight(1f)
                        ) { Text("以本地为准") }
                    }
                }

                else -> {
                    Button(
                        onClick = actions.onSyncNow,
                        enabled = !syncing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (syncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (syncing) "正在同步…" else "立即同步")
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundSyncCard(
    schedule: SyncScheduleSettings,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "后台同步",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = syncScheduleSummary(schedule),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "配置后台同步规则",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DangerZoneCard(
    enabled: Boolean,
    onDisconnectRequest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "危险操作",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "断开后远程配置与本地 .git 将被移除，笔记文件保留。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onDisconnectRequest,
                enabled = enabled,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.SyncDisabled,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("断开 Git 同步")
            }
        }
    }
}

@Composable
private fun StatusInfoLine(
    icon: ImageVector,
    text: String,
    maxLines: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (destructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private data class SyncVisual(
    val label: String,
    val subtitle: String?,
    val icon: ImageVector,
    val container: Color,
    val content: Color
)

@Composable
private fun syncStatusVisual(sync: GitSyncStatus): SyncVisual {
    val colors = MaterialTheme.colorScheme
    return when (effectiveSyncPhase(sync)) {
        GitSyncPhase.CONFLICT -> SyncVisual(
            label = "有 ${sync.conflictCount} 个冲突待解决",
            subtitle = "请进入冲突页逐项处理，全部解决后完成合并并推送",
            icon = Icons.Default.SyncProblem,
            container = colors.errorContainer,
            content = colors.onErrorContainer
        )

        GitSyncPhase.SYNCING -> SyncVisual(
            label = "正在同步…",
            subtitle = "正在提交、拉取并推送笔记",
            icon = Icons.Default.Sync,
            container = colors.secondaryContainer,
            content = colors.onSecondaryContainer
        )

        GitSyncPhase.UNRELATED_HISTORIES -> SyncVisual(
            label = "需要选择保留哪一方",
            subtitle = "本地与远端提交历史无关",
            icon = Icons.Default.Warning,
            container = colors.tertiaryContainer,
            content = colors.onTertiaryContainer
        )

        GitSyncPhase.ERROR -> SyncVisual(
            label = "同步失败",
            subtitle = sync.error ?: sync.lastMessage ?: "请检查网络或仓库权限后重试",
            icon = Icons.Default.ErrorOutline,
            container = colors.errorContainer,
            content = colors.onErrorContainer
        )

        GitSyncPhase.IDLE -> when {
            sync.dirty -> SyncVisual(
                label = "有未同步的修改",
                subtitle = "点击立即同步提交并推送本地更改",
                icon = Icons.Default.Warning,
                container = colors.tertiaryContainer,
                content = colors.onTertiaryContainer
            )

            sync.ahead > 0 -> SyncVisual(
                label = "有 ${sync.ahead} 个本地提交待推送",
                subtitle = "点击立即同步推送到远端分支",
                icon = Icons.Default.Warning,
                container = colors.tertiaryContainer,
                content = colors.onTertiaryContainer
            )

            sync.lastSyncAt == null -> SyncVisual(
                label = "尚未同步",
                subtitle = "点击立即同步开始首次同步",
                icon = Icons.Default.Sync,
                container = colors.surfaceVariant,
                content = colors.onSurfaceVariant
            )

            else -> SyncVisual(
                label = "已同步",
                subtitle = sync.lastMessage ?: "本地笔记与远端分支保持一致",
                icon = Icons.Default.CheckCircle,
                container = colors.primaryContainer,
                content = colors.onPrimaryContainer
            )
        }

        GitSyncPhase.NOT_CONFIGURED -> SyncVisual(
            label = "未配置",
            subtitle = null,
            icon = Icons.Default.Sync,
            container = colors.surfaceVariant,
            content = colors.onSurfaceVariant
        )
    }
}

private fun shortStatusText(sync: GitSyncStatus): String = when (effectiveSyncPhase(sync)) {
    GitSyncPhase.NOT_CONFIGURED -> "未配置"
    GitSyncPhase.SYNCING -> "正在同步…"
    GitSyncPhase.CONFLICT -> "有 ${sync.conflictCount} 个冲突"
    GitSyncPhase.UNRELATED_HISTORIES -> "需要选择保留哪一方"
    GitSyncPhase.ERROR -> "同步失败"
    GitSyncPhase.IDLE -> when {
        sync.dirty -> "有未同步的修改"
        sync.ahead > 0 -> "有 ${sync.ahead} 个提交待推送"
        sync.lastSyncAt == null -> "尚未同步"
        else -> "已同步"
    }
}

private fun syncScheduleSummary(schedule: SyncScheduleSettings): String {
    if (!schedule.enabled) return "已关闭 · 点击配置后台定时同步规则"
    val interval = formatSyncIntervalLabel(schedule.intervalMinutes)
    val network = if (schedule.wifiOnly) "仅 Wi-Fi" else "任意网络"
    return "已开启 · $interval · $network"
}

/** 兼容旧状态：phase 为 IDLE 但最后消息是“历史无关”时，仍按待选择处理。 */
private fun effectiveSyncPhase(sync: GitSyncStatus): GitSyncPhase =
    if (sync.phase == GitSyncPhase.IDLE && sync.lastMessage == GitSyncManager.UNRELATED_MESSAGE) {
        GitSyncPhase.UNRELATED_HISTORIES
    } else {
        sync.phase
    }

private fun backgroundSyncBrief(schedule: SyncScheduleSettings): String {
    if (!schedule.enabled) return "已关闭"
    val interval = formatSyncIntervalLabel(schedule.intervalMinutes)
    val network = if (schedule.wifiOnly) "仅 Wi-Fi" else "任意网络"
    return "$interval · $network"
}

private val syncTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun formatSyncTime(timeMillis: Long): String {
    val zone = ZoneId.systemDefault()
    val dateTime = Instant.ofEpochMilli(timeMillis).atZone(zone)
    val today = Instant.now().atZone(zone).toLocalDate()
    val date = dateTime.toLocalDate()
    return when {
        date == today -> "今天 ${dateTime.format(syncTimeFormatter)}"
        date == today.minusDays(1) -> "昨天 ${dateTime.format(syncTimeFormatter)}"
        date.year == today.year -> "${date.monthValue}月${date.dayOfMonth}日 ${dateTime.format(syncTimeFormatter)}"
        else -> "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    }
}
