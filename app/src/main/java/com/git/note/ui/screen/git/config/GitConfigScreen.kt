package com.git.note.ui.screen.git.config

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.git.note.data.git.GitAuthType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitConfigScreen(
    state: GitConfigState,
    actions: GitConfigActions
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        actions.onMessageShown()
    }

    when (val dialog = state.dialog) {
        is GitConfigDialog.BranchSwitch -> AlertDialog(
            onDismissRequest = actions.onDialogDismiss,
            title = { Text("切换分支 ${dialog.fromBranch} → ${dialog.toBranch}") },
            text = {
                Text(
                    buildString {
                        append("本地笔记文件会保留，但会移除本地 Git 元数据（.git），旧分支未推送的本地提交历史将丢失。")
                        append("将按新分支「${dialog.toBranch}」重新初始化。")
                        if (dialog.autoSyncOnSave) {
                            append("保存后会立即在新分支执行首次同步；若远端该分支已有内容，会按合并规则处理或提示你选择保留哪一方。")
                        } else {
                            append("当前未开启「保存后自动同步」，保存后不会自动同步，可稍后在 Git 同步页点击「立即同步」。")
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = actions.onBranchSwitchConfirm) {
                    Text("确认切换", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = actions.onDialogDismiss) { Text("取消") }
            },
        )

        null -> Unit
    }

    Scaffold(
        topBar = {
            Column {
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
                if (state.testing || state.busy) {
                    androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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
            ConfigForm(state = state, actions = actions)
        }
    }
}

@Composable
private fun ConfigForm(
    state: GitConfigState,
    actions: GitConfigActions
) {
    val form = state.form
    // 「更多设置」默认收起：包含 HTTP 开关、自签证书、提交账号与默认 commit 信息
    var showMore by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var certificateFileError by remember { mutableStateOf<String?>(null) }
    val certificatePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("无法读取证书文件")
        }.onSuccess { content ->
            if (content.length > 64 * 1024) {
                certificateFileError = "证书文件过大（最多 64 KB）"
            } else {
                certificateFileError = null
                actions.onCertificateChange(content)
            }
        }.onFailure { error ->
            certificateFileError = error.message ?: "读取证书文件失败"
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "远程仓库", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = form.remoteUrl,
                onValueChange = actions.onUrlChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("仓库地址") },
                placeholder = {
                    Text(
                        text = if (form.useHttp) {
                            "http://192.168.1.10/notes.git"
                        } else {
                            "https://github.com/you/notes.git"
                        }
                    )
                },
                supportingText = {
                    if (form.remoteUrl.isNotBlank()) {
                        Text("使用 HTTP / 自签证书等选项可在下方「更多设置」中配置")
                    }
                },
                singleLine = true,
                enabled = !state.busy
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "认证方式", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.weight(1f))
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
                SecretField(
                    value = form.secret,
                    visible = state.secretVisible,
                    label = if (state.canReuseSavedSecret) "密码（留空则保留当前密码）" else "密码",
                    enabled = !state.busy,
                    onValueChange = actions.onSecretChange,
                    onToggleVisibility = actions.onToggleSecretVisibility
                )
            } else {
                SecretField(
                    value = form.secret,
                    visible = state.secretVisible,
                    label = if (state.canReuseSavedSecret) "访问令牌（留空则保留当前令牌）" else "访问令牌（PAT）",
                    enabled = !state.busy,
                    onValueChange = actions.onSecretChange,
                    onToggleVisibility = actions.onToggleSecretVisibility
                )
            }

            HorizontalDivider()

            // 更多设置默认关闭，避免首次配置信息过载
            TextButton(
                onClick = { showMore = !showMore },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (showMore) "收起更多设置" else "更多设置（HTTP、自签证书、提交账号与 commit 信息）",
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (showMore) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (showMore) "收起" else "展开"
                )
            }

            if (showMore) {
                // HTTP / HTTPS 开关
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "使用 HTTP（明文）", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (form.useHttp) {
                                "当前使用 http://，仅建议在局域网或可信的自建 Git 服务中使用"
                            } else {
                                "当前使用 https://，加密传输（推荐）"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (form.useHttp) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Switch(
                        checked = form.useHttp,
                        onCheckedChange = actions.onUseHttpChange,
                        enabled = !state.busy
                    )
                }

                HorizontalDivider()

                // HTTPS 自签证书
                Text(text = "HTTPS 自签证书（可选）", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = form.customCertificate,
                    onValueChange = {
                        certificateFileError = null
                        actions.onCertificateChange(it)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("PEM 证书内容") },
                    placeholder = { Text("-----BEGIN CERTIFICATE-----\n...\n-----END CERTIFICATE-----") },
                    supportingText = {
                        Text("添加后仅额外信任该证书与系统根证书，仍校验域名；仅在 HTTPS 下生效")
                    },
                    isError = state.certificateError != null || certificateFileError != null,
                    minLines = 3,
                    maxLines = 6,
                    enabled = !state.busy
                )
                val certError = certificateFileError ?: state.certificateError
                if (certError != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = certError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { certificatePicker.launch(arrayOf("*/*")) },
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("选择证书文件")
                    }
                    if (form.customCertificate.isNotBlank()) {
                        TextButton(
                            onClick = {
                                certificateFileError = null
                                actions.onCertificateChange("")
                            },
                            enabled = !state.busy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("清除证书", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = form.authorName,
                    onValueChange = actions.onAuthorNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("提交账号（可选）") },
                    placeholder = { Text("为空时提交人身份为邮箱，不为空时为该账号") },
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

            FilledTonalButton(
                onClick = actions.onTestConnection,
                enabled = state.canTest,
                modifier = Modifier.fillMaxWidth()
            ) {
                when {
                    state.testing -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("正在测试连接…")
                    }

                    state.testSuccess -> {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("连接已通过")
                    }

                    else -> Text("测试连接")
                }
            }

            state.testMessage?.let { message ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (state.testSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = if (state.testSuccess) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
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
            }
            if (!state.testSuccess && !state.testing) {
                state.testBlockedReason?.let { reason ->
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                    leadingIcon = if (branch == form.branch) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "当前选择",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        actions.onBranchSelect(branch)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                    if (form.branch.isBlank()) {
                        Text(
                            text = "请选择目标分支",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = actions.onBack,
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f)
                ) { Text("取消") }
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
            if (!state.canSave && !state.busy) {
                state.saveBlockedReason?.let { reason ->
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }
        }
    }
}

@Composable
private fun SecretField(
    value: String,
    visible: Boolean,
    label: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    onToggleVisibility: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            IconButton(onClick = onToggleVisibility, enabled = enabled) {
                Icon(
                    imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "隐藏密钥" else "显示密钥"
                )
            }
        }
    )
}
