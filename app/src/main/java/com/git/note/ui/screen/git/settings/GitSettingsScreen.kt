package com.git.note.ui.screen.git.settings

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.git.note.data.git.GitAuthType
import com.git.note.data.git.GitSyncPhase
import com.git.note.data.git.GitSyncStatus
import com.git.note.ui.screen.git.components.GitBackgroundSyncDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitSettingsScreen(
    state: GitSettingsState,
    actions: GitSettingsActions
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showBackgroundSyncDialog by remember { mutableStateOf(false) }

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
            onConfirm = actions.onDisconnectConfirm,
            onDismiss = actions.onDialogDismiss,
        )
        GitSettingsDialog.AdoptRemote -> ConfirmDialog(
            title = "采用远端版本",
            body = "本地尚未同步的笔记将被远端内容覆盖，且无法从本机恢复。",
            confirmLabel = "采用远端版本",
            onConfirm = actions.onAdoptRemoteConfirm,
            onDismiss = actions.onDialogDismiss,
        )
        GitSettingsDialog.AdoptLocal -> ConfirmDialog(
            title = "以本地为准（强制推送）",
            body = "将强制用本地笔记覆盖远端分支历史，其他设备上未拉取的提交会丢失。",
            confirmLabel = "以本地为准",
            onConfirm = actions.onAdoptLocalConfirm,
            onDismiss = actions.onDialogDismiss,
        )
        is GitSettingsDialog.BranchSwitch -> ConfirmDialog(
            title = "切换分支 ${state.dialog.fromBranch} → ${state.dialog.toBranch}",
            body = "本地笔记会保留，但会删除本地 Git 元数据（.git）并按新分支 ${state.dialog.toBranch} 重新初始化，然后执行同步。若远端该分支已有内容，会按合并规则处理或提示你选择保留哪一方。",
            confirmLabel = "移除 .git 并切换",
            onConfirm = actions.onBranchSwitchConfirm,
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
            TopAppBar(
                title = { Text(text = state.title) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showBackgroundSyncDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "后台同步规则设置"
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (state.editing) {
                ConfigForm(state = state, actions = actions)
            } else {
                ConfiguredPanel(state = state, actions = actions)
            }
        }
    }
}

@Composable
private fun ConfigForm(
    state: GitSettingsState,
    actions: GitSettingsActions
) {
    val form = state.form
    // 「提交人账号 / 默认 commit 信息」默认收起，点击展开
    var showOptional by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "远程仓库", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = form.remoteUrl,
                onValueChange = actions.onUrlChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("仓库地址（HTTPS）") },
                placeholder = { Text("https://github.com/you/notes.git") },
                singleLine = true,
                enabled = !state.busy
            )

            Text(text = "认证方式", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GitAuthType.entries.forEach { type ->
                    FilterChip(
                        selected = form.authType == type,
                        onClick = { actions.onAuthTypeChange(type) },
                        label = { Text(type.label) },
                        enabled = !state.busy
                    )
                }
            }

            if (form.authType == GitAuthType.BASIC) {
                OutlinedTextField(
                    value = form.username,
                    onValueChange = actions.onUsernameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("用户名") },
                    singleLine = true,
                    enabled = !state.busy
                )
                OutlinedTextField(
                    value = form.secret,
                    onValueChange = actions.onSecretChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            if (state.canReuseSavedSecret) "密码（留空则保留当前密码）" else "密码"
                        )
                    },
                    singleLine = true,
                    enabled = !state.busy,
                    visualTransformation = PasswordVisualTransformation()
                )
            } else {
                OutlinedTextField(
                    value = form.secret,
                    onValueChange = actions.onSecretChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            if (state.canReuseSavedSecret) "访问令牌（留空则保留当前令牌）" else "访问令牌（PAT）"
                        )
                    },
                    singleLine = true,
                    enabled = !state.busy,
                    visualTransformation = PasswordVisualTransformation()
                )
            }

            // 用户名（提交人账号）与 commit 信息默认收起，点击展开
            TextButton(
                onClick = { showOptional = !showOptional },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (showOptional) "收起更多设置" else "更多设置（用户名、commit 信息）",
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (showOptional) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (showOptional) "收起" else "展开"
                )
            }

            if (showOptional) {
                OutlinedTextField(
                    value = form.authorName,
                    onValueChange = actions.onAuthorNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("账号（可选）") },
                    placeholder = { Text("为空时提交人身份为用户名，不为空时为该账号") },
                    singleLine = true,
                    enabled = !state.busy
                )

                OutlinedTextField(
                    value = form.commitMessage,
                    onValueChange = actions.onCommitMessageChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("默认提交信息（commit message）") },
                    placeholder = { Text("同步本地更改") },
                    singleLine = true,
                    enabled = !state.busy
                )
            }

            OkButton(
                label = when {
                    state.testing -> "正在测试连接…"
                    state.testSuccess -> "连接已通过"
                    else -> "测试连接"
                },
                enabled = state.canTest,
                busy = state.testing,
                onClick = actions.onTestConnection
            )

            state.testMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.testSuccess) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }

            if (state.testSuccess) {
                HorizontalDivider()
                Text(text = "目标分支", style = MaterialTheme.typography.labelLarge)
                if (state.branches.isEmpty()) {
                    Text(
                        text = "远端暂无分支，保存后将创建 ${form.branch.ifBlank { "main" }} 分支",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = form.branch,
                        onValueChange = actions.onBranchSelect,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("分支名") },
                        singleLine = true,
                        enabled = !state.busy
                    )
                } else {
                    // 测试连接成功后，目标分支从远端分支列表中下拉选择（select）
                    var expanded by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { expanded = true },
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = form.branch.ifBlank { "请选择分支" },
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "选择分支"
                            )
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            state.branches.forEach { branch ->
                                DropdownMenuItem(
                                    text = { Text(branch) },
                                    onClick = {
                                        actions.onBranchSelect(branch)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "保存后自动同步", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "保存后立即执行首次同步（提交 → fetch → 合并 → push）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = form.autoSyncOnSave,
                        onCheckedChange = actions.onAutoSyncChange,
                        enabled = !state.busy
                    )
                }
            }

            state.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.status.configured) {
                    OutlinedButton(
                        onClick = actions.onCancelEdit,
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f)
                    ) { Text("取消") }
                }
                Button(
                    onClick = actions.onSave,
                    enabled = state.canSave,
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (form.autoSyncOnSave) "保存并同步" else "保存")
                }
            }
        }
    }
}

@Composable
private fun ConfiguredPanel(
    state: GitSettingsState,
    actions: GitSettingsActions
) {
    val sync = state.status
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = "远程仓库", style = MaterialTheme.typography.titleMedium)
            InfoLine("地址", sync.remoteUrl)
            InfoLine("分支", sync.branch)
            InfoLine(
                "认证",
                when (sync.authType) {
                    GitAuthType.BASIC -> if (sync.username.isBlank()) "账号密码" else "账号 ${sync.username}"
                    GitAuthType.TOKEN -> "访问令牌"
                }
            )
            InfoLine("提交人", sync.authorName.ifBlank {
                if (sync.authType == GitAuthType.BASIC && sync.username.isNotBlank()) {
                    "用户名 ${sync.username}"
                } else {
                    "邮箱 gitnote@local"
                }
            })
            InfoLine("提交信息", sync.commitMessage)
            InfoLine("状态", statusText(sync))
            sync.lastSyncAt?.let { at ->
                InfoLine("上次同步", formatTime(at) + (sync.lastMessage?.let { " · $it" } ?: ""))
            }
            sync.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            HorizontalDivider()
            OkButton(
                label = if (state.busy || sync.phase == GitSyncPhase.SYNCING) "正在同步…" else "立即同步",
                enabled = !state.busy && sync.phase != GitSyncPhase.SYNCING && sync.phase != GitSyncPhase.CONFLICT,
                busy = state.busy || sync.phase == GitSyncPhase.SYNCING,
                onClick = actions.onSyncNow
            )
            if (sync.phase == GitSyncPhase.CONFLICT) {
                OutlinedButton(
                    onClick = actions.onOpenConflicts,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("解决冲突（${sync.conflictCount}）") }
            }
            if (sync.phase == GitSyncPhase.UNRELATED_HISTORIES) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = actions.onEditConfig,
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f)
                ) { Text("编辑配置") }
                TextButton(
                    onClick = actions.onDisconnectRequest,
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f)
                ) { Text("断开同步") }
            }
        }
    }
}

@Composable
private fun OkButton(
    label: String,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(label)
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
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
private fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun formatTime(at: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(at))

private fun statusText(sync: GitSyncStatus): String = when (sync.phase) {
    GitSyncPhase.NOT_CONFIGURED -> ""
    GitSyncPhase.SYNCING -> "正在同步…"
    GitSyncPhase.CONFLICT -> "有 ${sync.conflictCount} 个冲突待解决"
    GitSyncPhase.UNRELATED_HISTORIES -> "本地与远端提交历史无关，请选择保留哪一方"
    GitSyncPhase.ERROR -> sync.error ?: "上次同步失败"
    GitSyncPhase.IDLE -> when {
        sync.dirty -> "有未同步的修改（点击立即同步）"
        sync.ahead > 0 -> "有 ${sync.ahead} 个本地提交待推送"
        else -> sync.lastMessage ?: if (sync.lastSyncAt == null) "尚未同步" else "空闲"
    }
}
