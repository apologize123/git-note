package com.git.note.ui.screen.git.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.git.GitAuthType
import com.git.note.data.git.GitPreferences
import com.git.note.data.git.GitSyncManager
import com.git.note.data.git.GitSyncPhase
import com.git.note.data.sync.SyncSchedulePreferences
import com.git.note.data.sync.SyncScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GitSettingsViewModel(
    savedStateHandle: SavedStateHandle,
    val router: GitSettingsDestination,
    private val syncManager: GitSyncManager,
    private val gitPreferences: GitPreferences,
    private val syncSchedulePreferences: SyncSchedulePreferences,
    private val syncScheduler: SyncScheduler
) : ViewModel() {

    private val saved = gitPreferences.current()

    private val _stateFlow: MutableStateFlow<GitSettingsState> = MutableStateFlow(
        GitSettingsState(
            status = syncManager.statusFlow.value,
            editing = saved == null,
            form = saved?.toForm() ?: GitConfigForm()
        )
    )

    val stateFlow: StateFlow<GitSettingsState> = _stateFlow.asStateFlow()

    private var testJob: Job? = null

    init {
        syncManager.statusFlow
            .onEach { status ->
                _stateFlow.update { state ->
                    state.copy(status = status, busy = state.busy && status.phase == GitSyncPhase.SYNCING)
                }
            }
            .launchIn(viewModelScope)
        viewModelScope.launch { syncManager.refreshStatus() }
        viewModelScope.launch {
            syncSchedulePreferences.settings.collect { schedule ->
                _stateFlow.update { it.copy(syncSchedule = schedule) }
            }
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        syncSchedulePreferences.setEnabled(enabled)
        syncScheduler.apply()
    }

    fun setSyncIntervalMinutes(minutes: Long) {
        syncSchedulePreferences.setIntervalMinutes(minutes)
        syncScheduler.apply()
    }

    fun setWifiOnly(wifiOnly: Boolean) {
        syncSchedulePreferences.setWifiOnly(wifiOnly)
        syncScheduler.apply()
    }

    private fun com.git.note.data.git.GitConfig.toForm() = GitConfigForm(
        remoteUrl = remoteUrl,
        authType = authType,
        username = username,
        authorName = authorName,
        commitMessage = commitMessage,
        secret = "",
        branch = branch,
        autoSyncOnSave = autoSyncOnSave,
    )

    /**
     * 修改表单。[invalidateTest] 为 true 时（地址、认证方式、账号或凭据变化）需要重新测试连接；
     * 选择分支、切换自动同步开关不影响已通过的连接测试结果，不应清空测试状态。
     */
    fun updateForm(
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

    fun editConfig() {
        val config = gitPreferences.current()
        testJob?.cancel()
        _stateFlow.update { state ->
            state.copy(
                editing = true,
                form = config?.toForm() ?: GitConfigForm(),
                testSuccess = false,
                branches = emptyList(),
                testMessage = null,
                error = null,
                testing = false,
            )
        }
    }

    fun cancelEdit() {
        testJob?.cancel()
        _stateFlow.update { it.copy(editing = false, testing = false, testSuccess = false, testMessage = null, error = null) }
    }

    fun testConnection() {
        val state = _stateFlow.value
        val form = state.form
        if (!state.canTest) return
        _stateFlow.update { it.copy(testing = true, testSuccess = false, testMessage = null, error = null) }
        testJob?.cancel()
        testJob = viewModelScope.launch {
            val result = syncManager.testConnection(
                remoteUrl = form.remoteUrl.trim(),
                authType = form.authType,
                username = form.username.trim(),
                secret = form.secret.trim().ifBlank { null },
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
        // 已同步过的仓库切换分支：先提示会重置本地 .git，再按新分支重新初始化
        val branchChange = syncManager.branchChange(gitPreferences.current(), state.form.branch)
        if (branchChange != null) {
            _stateFlow.update {
                it.copy(dialog = GitSettingsDialog.BranchSwitch(branchChange.first, branchChange.second))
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
                remoteUrl = form.remoteUrl.trim(),
                branch = form.branch.trim(),
                authType = form.authType,
                username = form.username.trim(),
                authorName = form.authorName.trim(),
                commitMessage = form.commitMessage.trim(),
                secret = form.secret.trim().ifBlank { null },
                autoSyncOnSave = form.autoSyncOnSave,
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
                    _stateFlow.update {
                        it.copy(
                            busy = false,
                            editing = false,
                            testSuccess = false,
                            testMessage = null,
                            error = null,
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

    fun syncNow() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(busy = true, error = null) }
            val result = syncManager.sync()
            _stateFlow.update { it.copy(busy = false) }
            val status = syncManager.statusFlow.value
            val message = result.fold(
                onSuccess = {
                    when (status.phase) {
                        GitSyncPhase.CONFLICT -> "有 ${status.conflictCount} 个冲突待解决"
                        GitSyncPhase.UNRELATED_HISTORIES -> GitSyncManager.UNRELATED_MESSAGE
                        else -> status.lastMessage ?: "同步完成"
                    }
                },
                onFailure = { status.error ?: it.message ?: "同步失败" },
            )
            _stateFlow.update { it.copy(message = message) }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(dialog = null, busy = true) }
            syncManager.disconnect()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    editing = true,
                    form = GitConfigForm(),
                    testSuccess = false,
                    branches = emptyList(),
                    testMessage = null,
                    error = null,
                    message = "已断开 Git 同步",
                )
            }
        }
    }

    fun adoptRemote() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(dialog = null, busy = true) }
            val result = syncManager.adoptRemote()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    message = result.fold(
                        onSuccess = { "已采用远端版本" },
                        onFailure = { error -> error.message ?: "采用远端版本失败" },
                    ),
                )
            }
        }
    }

    fun adoptLocal() {
        viewModelScope.launch {
            _stateFlow.update { it.copy(dialog = null, busy = true) }
            val result = syncManager.adoptLocal()
            _stateFlow.update {
                it.copy(
                    busy = false,
                    message = result.fold(
                        onSuccess = { "已用本地笔记覆盖远端" },
                        onFailure = { error -> error.message ?: "以本地为准推送失败" },
                    ),
                )
            }
        }
    }

    fun showDialog(dialog: GitSettingsDialog) {
        _stateFlow.update { it.copy(dialog = dialog) }
    }

    fun dismissDialog() {
        _stateFlow.update { it.copy(dialog = null) }
    }

    fun messageShown() {
        _stateFlow.update { it.copy(message = null) }
    }
}
