package com.git.note.ui.screen.git.config

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.git.GitAuthType
import com.git.note.data.git.GitConfig
import com.git.note.data.git.GitPreferences
import com.git.note.data.git.GitSyncManager
import com.git.note.data.git.GitSyncPhase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GitConfigViewModel(
    savedStateHandle: SavedStateHandle,
    private val syncManager: GitSyncManager,
    private val gitPreferences: GitPreferences
) : ViewModel() {

    private val savedConfig = gitPreferences.current()

    private val _stateFlow: MutableStateFlow<GitConfigState> = MutableStateFlow(
        GitConfigState(
            title = if (savedConfig == null) "连接 Git 仓库" else "Git 连接配置",
            status = syncManager.statusFlow.value,
            form = savedConfig?.toForm() ?: GitConfigForm()
        )
    )
    val stateFlow: StateFlow<GitConfigState> = _stateFlow.asStateFlow()

    private var testJob: Job? = null

    init {
        syncManager.statusFlow
            .onEach { status -> _stateFlow.update { it.copy(status = status) } }
            .launchIn(viewModelScope)
    }

    private fun GitConfig.toForm() = GitConfigForm(
        remoteUrl = remoteUrl,
        useHttp = remoteUrl.trim().startsWith("http://"),
        authType = authType,
        username = username,
        authorName = authorName,
        commitMessage = commitMessage,
        customCertificate = customCertificate,
        secret = "",
        branch = branch,
        autoSyncOnSave = autoSyncOnSave,
    )

    /**
     * 修改表单。[invalidateTest] 为 true 时（地址、协议、认证方式、账号、凭据或证书变化）需要重新测试连接；
     * 选择分支、切换自动同步开关不影响已通过的连接测试结果。
     */
    private fun updateForm(
        invalidateTest: Boolean = true,
        transform: (GitConfigForm) -> GitConfigForm
    ) {
        _stateFlow.update { state ->
            state.copy(
                form = transform(state.form),
                testSuccess = if (invalidateTest) false else state.testSuccess,
                testMessage = if (invalidateTest) null else state.testMessage,
                error = if (invalidateTest) null else state.error,
            )
        }
    }

    fun onUrlChange(value: String) {
        updateForm { it.copy(remoteUrl = value) }
    }

    fun onUseHttpChange(useHttp: Boolean) {
        updateForm { form ->
            val trimmed = form.remoteUrl.trim()
            val updated = when {
                trimmed.startsWith("https://") ->
                    if (useHttp) "http://" + trimmed.removePrefix("https://") else trimmed
                trimmed.startsWith("http://") ->
                    if (useHttp) trimmed else "https://" + trimmed.removePrefix("http://")
                else -> trimmed
            }
            form.copy(useHttp = useHttp, remoteUrl = updated)
        }
    }

    fun onAuthTypeChange(type: GitAuthType) {
        updateForm { it.copy(authType = type) }
    }

    fun onUsernameChange(value: String) {
        updateForm { it.copy(username = value) }
    }

    fun onAuthorNameChange(value: String) {
        updateForm { it.copy(authorName = value) }
    }

    fun onCommitMessageChange(value: String) {
        updateForm { it.copy(commitMessage = value) }
    }

    fun onCertificateChange(value: String) {
        updateForm { it.copy(customCertificate = value) }
    }

    fun onSecretChange(value: String) {
        updateForm { it.copy(secret = value) }
    }

    fun toggleSecretVisibility() {
        _stateFlow.update { it.copy(secretVisible = !it.secretVisible) }
    }

    fun onBranchSelect(branch: String) {
        updateForm(invalidateTest = false) { it.copy(branch = branch) }
    }

    fun onAutoSyncChange(enabled: Boolean) {
        updateForm(invalidateTest = false) { it.copy(autoSyncOnSave = enabled) }
    }

    fun testConnection() {
        val state = _stateFlow.value
        if (!state.canTest) return
        val form = state.form
        _stateFlow.update { it.copy(testing = true, testSuccess = false, testMessage = null, error = null) }
        testJob?.cancel()
        testJob = viewModelScope.launch {
            val result = syncManager.testConnection(
                remoteUrl = state.effectiveRemoteUrl,
                authType = form.authType,
                username = form.username.trim(),
                secret = form.secret.trim().ifBlank { null },
                customCertificate = form.customCertificate,
            )
            result.fold(
                onSuccess = { branches ->
                    val current = _stateFlow.value
                    val initialBranch = current.form.branch.ifBlank {
                        when {
                            branches.isEmpty() -> "main"
                            "main" in branches -> "main"
                            "master" in branches -> "master"
                            branches.size == 1 -> branches.first()
                            else -> ""
                        }
                    }
                    _stateFlow.update {
                        it.copy(
                            testing = false,
                            testSuccess = true,
                            branches = branches,
                            form = it.form.copy(branch = initialBranch),
                            testMessage = if (branches.isEmpty()) {
                                "连接成功 · 远端暂无分支，将创建 ${initialBranch.ifBlank { "main" }} 分支"
                            } else {
                                "连接成功 · 发现 ${branches.size} 个分支"
                            },
                        )
                    }
                },
                onFailure = { error ->
                    _stateFlow.update {
                        it.copy(
                            testing = false,
                            testSuccess = false,
                            branches = emptyList(),
                            testMessage = error.message ?: "连接失败",
                        )
                    }
                },
            )
        }
    }

    fun save() {
        val state = _stateFlow.value
        if (!state.canSave) {
            _stateFlow.update { it.copy(error = "请先测试连接并选择分支") }
            return
        }
        val branchChange = syncManager.branchChange(gitPreferences.current(), state.form.branch)
        if (branchChange != null) {
            _stateFlow.update {
                it.copy(
                    dialog = GitConfigDialog.BranchSwitch(
                        branchChange.first,
                        branchChange.second,
                        state.form.autoSyncOnSave
                    )
                )
            }
            return
        }
        performSave(resetForBranchChange = false)
    }

    fun confirmBranchSwitch() {
        _stateFlow.update { it.copy(dialog = null) }
        performSave(resetForBranchChange = true)
    }

    private fun performSave(resetForBranchChange: Boolean) {
        val state = _stateFlow.value
        if (!state.canSave) return
        val form = state.form
        viewModelScope.launch {
            _stateFlow.update { it.copy(busy = true, error = null) }
            val result = syncManager.configure(
                remoteUrl = state.effectiveRemoteUrl,
                branch = form.branch.trim(),
                authType = form.authType,
                username = form.username.trim(),
                authorName = form.authorName.trim(),
                commitMessage = form.commitMessage.trim(),
                secret = form.secret.trim().ifBlank { null },
                autoSyncOnSave = form.autoSyncOnSave,
                customCertificate = form.customCertificate,
                resetForBranchChange = resetForBranchChange,
            )
            result.fold(
                onSuccess = {
                    val status = syncManager.statusFlow.value
                    val message = when (status.phase) {
                        GitSyncPhase.CONFLICT -> "有 ${status.conflictCount} 个冲突待解决"
                        GitSyncPhase.UNRELATED_HISTORIES -> GitSyncManager.UNRELATED_MESSAGE
                        GitSyncPhase.ERROR -> status.error ?: "首次同步失败"
                        else -> status.lastMessage ?: "配置已保存"
                    }
                    val exit = when {
                        status.phase == GitSyncPhase.CONFLICT -> GitConfigExit.CONFLICT
                        // 保存并同步后进入同步状态页，避免切换分支保存后直接退回设置页
                        form.autoSyncOnSave -> GitConfigExit.SYNC_STATUS
                        else -> GitConfigExit.BACK
                    }
                    _stateFlow.update {
                        it.copy(
                            busy = false,
                            exit = exit,
                            error = null,
                            secretVisible = false,
                            message = message,
                        )
                    }
                },
                onFailure = { error ->
                    _stateFlow.update { it.copy(busy = false, error = error.message ?: "保存失败") }
                },
            )
        }
    }

    fun showDialog(dialog: GitConfigDialog) = _stateFlow.update { it.copy(dialog = dialog) }
    fun dismissDialog() = _stateFlow.update { it.copy(dialog = null) }
    fun messageShown() = _stateFlow.update { it.copy(message = null) }
    fun exitHandled() = _stateFlow.update { it.copy(exit = null) }
}
