package com.git.note.ui.screen.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ForkRight
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.git.note.data.AppAboutInfo
import com.git.note.data.EditorSettings
import com.git.note.data.IndexStatus
import com.git.note.data.git.GitAuthType
import com.git.note.data.git.GitSyncPhase
import com.git.note.data.git.GitSyncStatus
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsState,
    actions: SettingsActions
) {
    if (state.isAboutDialogVisible) {
        state.aboutInfo?.let { aboutInfo ->
            AboutDialog(info = aboutInfo, onDismiss = actions.onDismissAbout)
        }
    }
    if (state.isAutoSaveDialogVisible) {
        AutoSaveDialog(
            enabled = state.autoSaveEnabled,
            delayMs = state.autoSaveDelayMs,
            onEnabledChange = actions.onAutoSaveEnabledChange,
            onDelayChange = actions.onAutoSaveDelayChange,
            onDismiss = actions.onDismissAutoSaveDialog
        )
    }
    if (state.isImageDirDialogVisible) {
        ImageDirDialog(
            input = state.imageDirInput,
            error = state.imageDirError,
            currentDir = state.imageDir,
            onInputChange = actions.onImageDirInputChange,
            onConfirm = actions.onConfirmImageDir,
            onDismiss = actions.onDismissImageDirDialog
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(text = state.title)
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
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(22.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
        ) {
            SettingsSection(title = "同步") {
                RemoteRepositoryCard(
                    sync = state.gitStatus,
                    onOpenGitSettings = actions.onOpenGitSettings,
                    onEditGitConfig = actions.onEditGitConfig,
                    onDisconnectGit = actions.onDisconnectGit
                )
            }

            SettingsSection(title = "编辑") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        SettingsListItem(
                            icon = Icons.Default.Tune,
                            title = "工具栏",
                            summary = "已显示 ${state.visibleToolbarCount} / ${state.totalToolbarCount} 项，可拖动排序、开关按钮",
                            onClick = actions.onOpenToolbarSettings,
                            badge = {
                                SettingsStatusBadge(
                                    text = "${state.visibleToolbarCount}/${state.totalToolbarCount}",
                                    tone = SettingsBadgeTone.NEUTRAL
                                )
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 68.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        SettingsListItem(
                            icon = Icons.Default.TextFields,
                            title = "字体大小",
                            summary = "编辑 ${state.fontSizes.editorSp.roundToInt()} sp" +
                                " · 正文 ${state.fontSizes.previewBodySp.roundToInt()} sp" +
                                " · H1 ${state.fontSizes.previewH1Sp.roundToInt()} sp",
                            onClick = actions.onOpenFontSettings
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 68.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        SettingsListItem(
                            icon = Icons.Default.Save,
                            title = "自动保存",
                            summary = if (state.autoSaveEnabled) {
                                "输入停顿 ${formatAutoSaveDelay(state.autoSaveDelayMs)} 后自动保存当前笔记"
                            } else {
                                "已关闭 · 返回、切到后台或手动保存时仍会保存"
                            },
                            onClick = actions.onShowAutoSaveDialog,
                            badge = {
                                SettingsStatusBadge(
                                    text = if (state.autoSaveEnabled) "已开启" else "已关闭",
                                    tone = if (state.autoSaveEnabled) {
                                        SettingsBadgeTone.POSITIVE
                                    } else {
                                        SettingsBadgeTone.NEUTRAL
                                    }
                                )
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 68.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        SettingsListItem(
                            icon = Icons.Default.Image,
                            title = "图片资源目录",
                            summary = "新插入的图片保存到笔记根目录下的 ${state.imageDir} 文件夹",
                            onClick = actions.onShowImageDirDialog,
                            badge = {
                                SettingsStatusBadge(
                                    text = state.imageDir,
                                    tone = SettingsBadgeTone.NEUTRAL
                                )
                            }
                        )
                    }
                }
            }

            SettingsSection(title = "索引") {
                SettingsEntryCard(
                    icon = Icons.Default.Search,
                    title = "全文索引",
                    onClick = actions.onOpenIndexSettings,
                    badge = {
                        val badge = indexBadgeInfo(state.indexStatus)
                        SettingsStatusBadge(
                            text = badge.text,
                            tone = badge.tone,
                            loading = badge.loading
                        )
                    }
                ) {
                    val rebuild = if (state.indexSettings.autoRebuildEnabled) {
                        "自动重建：${state.indexSettings.autoRebuildTiming.label}"
                    } else {
                        "自动重建已关闭"
                    }
                    SummaryText(text = "已索引 ${state.indexStatus.indexedCount} 篇 · $rebuild")
                    state.indexStatus.lastError?.let { error ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "最近错误：$error",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            SettingsSection(title = "应用") {
                SettingsEntryCard(
                    icon = Icons.Default.Info,
                    title = "关于",
                    onClick = actions.onShowAbout,
                    badge = {
                        state.aboutInfo?.let { info ->
                            SettingsStatusBadge(
                                text = "v${info.versionName}",
                                tone = SettingsBadgeTone.NEUTRAL
                            )
                        }
                    }
                ) {
                    SummaryText(
                        text = "查看应用信息、功能、技术栈与存储位置"
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoteRepositoryCard(
    sync: GitSyncStatus,
    onOpenGitSettings: () -> Unit,
    onEditGitConfig: () -> Unit,
    onDisconnectGit: () -> Unit
) {
    val badge = gitBadgeInfo(sync)
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = if (sync.configured) onOpenGitSettings else onEditGitConfig)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ForkRight,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Git 配置",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!sync.configured) {
                        Text(
                            text = "未连接远程仓库",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        RemoteInfoLine(
                            icon = Icons.AutoMirrored.Filled.CallSplit,
                            text = "分支 · ${sync.branch}",
                            maxLines = 1
                        )
                    }
                }
                SettingsStatusBadge(
                    text = badge.text,
                    tone = badge.tone,
                    loading = badge.loading
                )
            }

            if (!sync.configured) {
                Text(
                    text = "连接远程 Git 仓库后可同步、备份笔记并处理冲突。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onEditGitConfig,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("连接 Git 仓库")
                }
            } else {
                RemoteInfoLine(
                    icon = Icons.Default.Link,
                    text = "地址 · ${sync.remoteUrl}",
                    maxLines = 2
                )
                val account = when (sync.authType) {
                    GitAuthType.BASIC -> sync.username.ifBlank { "账号密码" }
                    GitAuthType.TOKEN -> "访问令牌"
                }
                RemoteInfoLine(
                    icon = Icons.Default.Person,
                    text = "账号 · $account",
                    maxLines = 1
                )
                if (sync.phase == GitSyncPhase.ERROR && !sync.error.isNullOrBlank()) {
                    Text(
                        text = sync.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEditGitConfig,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("编辑")
                    }
                    TextButton(
                        onClick = onDisconnectGit,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "断开 Git",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteInfoLine(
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
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatAutoSaveDelay(delayMs: Long): String {    val seconds = delayMs / 1000
    val millis = delayMs % 1000
    return if (millis == 0L) "${seconds} 秒" else "$seconds.${millis / 100} 秒"
}

private enum class SettingsBadgeTone {
    NEUTRAL,
    POSITIVE,
    WARNING,
    ERROR
}

private data class SettingsBadgeInfo(
    val text: String,
    val tone: SettingsBadgeTone,
    val loading: Boolean = false
)

private fun gitBadgeInfo(sync: GitSyncStatus): SettingsBadgeInfo {
    if (!sync.configured) return SettingsBadgeInfo("未配置", SettingsBadgeTone.NEUTRAL)
    val effectivePhase = if (
        sync.phase == GitSyncPhase.IDLE &&
        sync.lastMessage == com.git.note.data.git.GitSyncManager.UNRELATED_MESSAGE
    ) {
        GitSyncPhase.UNRELATED_HISTORIES
    } else {
        sync.phase
    }
    return when (effectivePhase) {
        GitSyncPhase.SYNCING -> SettingsBadgeInfo("同步中", SettingsBadgeTone.NEUTRAL, loading = true)
        GitSyncPhase.CONFLICT -> SettingsBadgeInfo("冲突 ${sync.conflictCount}", SettingsBadgeTone.ERROR)
        GitSyncPhase.UNRELATED_HISTORIES -> SettingsBadgeInfo("待选择", SettingsBadgeTone.WARNING)
        GitSyncPhase.ERROR -> SettingsBadgeInfo("同步失败", SettingsBadgeTone.ERROR)
        GitSyncPhase.NOT_CONFIGURED -> SettingsBadgeInfo("未配置", SettingsBadgeTone.NEUTRAL)
        GitSyncPhase.IDLE -> when {
            sync.dirty -> SettingsBadgeInfo("未同步", SettingsBadgeTone.WARNING)
            sync.ahead > 0 -> SettingsBadgeInfo("待推送", SettingsBadgeTone.WARNING)
            sync.lastSyncAt == null -> SettingsBadgeInfo("未同步", SettingsBadgeTone.NEUTRAL)
            else -> SettingsBadgeInfo("已同步", SettingsBadgeTone.POSITIVE)
        }
    }
}

private fun indexBadgeInfo(status: IndexStatus): SettingsBadgeInfo = when {
    status.isRebuilding -> SettingsBadgeInfo("重建中", SettingsBadgeTone.NEUTRAL, loading = true)
    status.lastError != null -> SettingsBadgeInfo("重建失败", SettingsBadgeTone.ERROR)
    status.isStale -> SettingsBadgeInfo("需重建", SettingsBadgeTone.WARNING)
    else -> SettingsBadgeInfo("正常", SettingsBadgeTone.POSITIVE)
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
        )
        content()
    }
}

@Composable
private fun SettingsEntryCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    badge: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (badge != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        badge()
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                content()
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "进入$title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsStatusBadge(
    text: String,
    tone: SettingsBadgeTone,
    loading: Boolean = false
) {
    val containerColor = when (tone) {
        SettingsBadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant
        SettingsBadgeTone.POSITIVE -> MaterialTheme.colorScheme.primaryContainer
        SettingsBadgeTone.WARNING -> MaterialTheme.colorScheme.tertiaryContainer
        SettingsBadgeTone.ERROR -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (tone) {
        SettingsBadgeTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
        SettingsBadgeTone.POSITIVE -> MaterialTheme.colorScheme.onPrimaryContainer
        SettingsBadgeTone.WARNING -> MaterialTheme.colorScheme.onTertiaryContainer
        SettingsBadgeTone.ERROR -> MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(10.dp),
                    strokeWidth = 1.5.dp,
                    color = contentColor
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SummaryText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun SettingsListItem(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    badge: (@Composable () -> Unit)? = null
) {
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (badge != null) {
                    badge()
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "进入$title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

/** 自动保存设置弹窗：开关 + 输入停顿延迟（修改即时持久化）。 */
@Composable
private fun AutoSaveDialog(
    enabled: Boolean,
    delayMs: Long,
    onEnabledChange: (Boolean) -> Unit,
    onDelayChange: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var delayMenuExpanded by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "自动保存") },
        text = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "输入停顿后自动保存",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "关闭后返回、切到后台或手动保存时仍会保存",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = enabled,
                        onCheckedChange = onEnabledChange
                    )
                }
                if (enabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "保存延迟",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { delayMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = formatAutoSaveDelay(delayMs),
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
                            EditorSettings.AUTO_SAVE_DELAY_OPTIONS_MS.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(text = formatAutoSaveDelay(option)) },
                                    onClick = {
                                        onDelayChange(option)
                                        delayMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "完成")
            }
        }
    )
}

/** 图片资源目录设置弹窗：修改笔记根目录下的图片文件夹名称（仅影响之后插入的图片）。 */
@Composable
private fun ImageDirDialog(
    input: String,
    error: String?,
    currentDir: String,
    onInputChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val validationError = EditorSettings.validateImageDirName(input)
    val shownError = error ?: validationError
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "图片资源目录") },
        text = {
            Column {
                Text(
                    text = "相对于笔记根目录的文件夹名称，当前为 $currentDir。修改后仅影响之后新插入的图片，已有 Markdown 图片链接保持不变。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = "目录名称") },
                    placeholder = { Text(text = EditorSettings.DEFAULT_IMAGE_DIR) },
                    singleLine = true,
                    isError = shownError != null,
                    supportingText = {
                        Text(text = shownError ?: "仅支持单层目录名，例如 media、assets")
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = validationError == null
            ) {
                Text(text = "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消")
            }
        }
    )
}

/** 「关于」弹窗：内容由 [AppAboutInfo] 根据当前项目与安装包信息生成。 */
@Composable
private fun AboutDialog(
    info: AppAboutInfo,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null
            )
        },
        title = {
            Text(text = "关于 ${info.appName}")
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = info.description,
                    style = MaterialTheme.typography.bodyMedium
                )

                AboutSectionTitle("版本信息")
                AboutInfoLine("版本", info.versionText)
                AboutInfoLine("包名", info.packageName)
                AboutInfoLine("SDK", "minSdk ${info.minSdk} · targetSdk ${info.targetSdk}")
                AboutInfoLine("运行环境", info.platform)

                AboutSectionTitle("主要功能")
                info.features.forEach { AboutBullet(it) }

                AboutSectionTitle("技术栈")
                info.techStack.forEach { AboutBullet(it) }

                AboutSectionTitle("存储位置")
                Text(
                    text = info.storageDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "关闭")
            }
        }
    )
}

@Composable
private fun AboutSectionTitle(text: String) {
    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun AboutInfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        )
    }
}

@Composable
private fun AboutBullet(text: String) {
    Text(
        text = "• $text",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
@Preview(name = "Settings")
private fun SettingsScreenPreview() {
    SettingsScreen(
        state = SettingsState(visibleToolbarCount = 12, totalToolbarCount = 16),
        actions = SettingsActions()
    )
}
