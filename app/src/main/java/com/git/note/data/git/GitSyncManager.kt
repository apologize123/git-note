package com.git.note.data.git

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Drives git sync for the note repository.
 *
 * Every operation takes [RepoLock] — the same lock note saves take — so a merge cannot run while
 * the editor is writing and a resolution cannot interleave with another sync. Every git call runs
 * on [io].
 *
 * A sync is always: commit local changes → fetch → merge (fast-forward or three-way) → push.
 * A rejected push means the remote moved between fetch and push, so it fetches and merges once
 * more; it never forces. A merge that conflicts leaves git in its MERGING state and the status in
 * [GitSyncPhase.CONFLICT] until the user resolves or aborts. Unrelated histories stop in
 * [GitSyncPhase.UNRELATED_HISTORIES] and wait for an explicit [adoptRemote] / [adoptLocal].
 */
class GitSyncManager(
    private val git: GitManager,
    private val credentials: GitPreferences,
    private val repoLock: RepoLock,
    private val noteChangeNotifier: NoteChangeNotifier,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    private val status = MutableStateFlow(GitSyncStatus())
    private val recovered = AtomicBoolean(false)

    val statusFlow: StateFlow<GitSyncStatus> = status.asStateFlow()

    init {
        CoroutineScope(SupervisorJob() + io).launch {
            ensureRecovered()
            refreshStatus()
        }
    }

    private suspend fun ensureRecovered() {
        if (recovered.compareAndSet(false, true)) {
            withContext(io) { runCatching { git.recoverStaleState() } }
        }
    }

    suspend fun refreshStatus() {
        val config = credentials.current()
        if (config == null) {
            status.value = GitSyncStatus()
            return
        }
        val current = status.value
        val persistedMessage = credentials.lastSync().second
        // 「历史无关」不是 git 仓库里的持久化状态，重启后仅凭 phase 会误判为 IDLE，
        // 结合内存/持久化的最后一条消息识别，避免显示成“已同步”却又提示历史无关。
        val keepUnrelated = current.phase == GitSyncPhase.UNRELATED_HISTORIES ||
            current.lastMessage == UNRELATED_MESSAGE ||
            persistedMessage == UNRELATED_MESSAGE
        publish(
            config = config,
            phase = if (keepUnrelated) GitSyncPhase.UNRELATED_HISTORIES else GitSyncPhase.IDLE,
            error = if (keepUnrelated) current.error else null,
        )
    }

    /**
     * Whether saving [branch] would switch away from the branch the existing repository was
     * configured for. The UI asks before resetting git metadata in that case.
     */
    fun branchChange(existing: GitConfig?, branch: String): Pair<String, String>? {
        if (existing == null) return null
        val target = branch.trim().ifBlank { GitManager.DEFAULT_BRANCH }
        if (!git.isInitialized() || existing.branch == target) return null
        return existing.branch to target
    }

    suspend fun configure(
        remoteUrl: String,
        branch: String,
        authType: GitAuthType,
        username: String,
        authorName: String,
        commitMessage: String,
        secret: String?,
        autoSyncOnSave: Boolean,
        customCertificate: String = "",
        resetForBranchChange: Boolean = false,
    ): Result<Unit> = runCatching {
        val url = normalizeUrl(remoteUrl)
        val branchName = normalizeBranch(branch)
        val existing = credentials.current()
        val cleanUser = if (authType == GitAuthType.BASIC) normalizeUsername(username) else ""
        val cleanAuthor = normalizeAuthorName(authorName)
        val cleanCommitMessage = normalizeCommitMessage(commitMessage)
        val cleanCertificate = normalizeCertificate(customCertificate)
        // 切换分支时旧的本地分支/历史与新分支不匹配，直接复用会导致
        // "Source ref refs/heads/<branch> doesn't resolve to any object"：
        // 先移除 .git（笔记文件保留），再按新分支重新初始化并同步。
        val shouldResetRepo = resetForBranchChange && branchChange(existing, branchName) != null
        val providedSecret = secret?.trim()?.takeIf { it.isNotBlank() }
        val effectiveSecret = providedSecret
            ?: existing?.takeIf { it.authType == authType }?.secret?.takeIf { it.isNotBlank() }
            ?: throw GitException(
                if (authType == GitAuthType.BASIC) "请输入密码" else "请输入访问令牌",
            )

        repoLock.mutex.withLock {
            withContext(io) {
                ensureRecovered()
                GitTlsTrust.apply(cleanCertificate)
                if (shouldResetRepo) {
                    git.deinit()
                    // 旧分支的同步时间与“同步完成”消息不再适用于新分支
                    credentials.clearLastSync()
                }
                val config = GitConfig(
                    remoteUrl = url,
                    branch = branchName,
                    authType = authType,
                    username = cleanUser,
                    secret = effectiveSecret,
                    authorName = cleanAuthor,
                    commitMessage = cleanCommitMessage,
                    customCertificate = cleanCertificate,
                    autoSyncOnSave = autoSyncOnSave,
                )
                credentials.save(
                    remoteUrl = url,
                    branch = branchName,
                    authType = authType,
                    username = cleanUser,
                    authorName = cleanAuthor,
                    commitMessage = cleanCommitMessage,
                    secret = effectiveSecret,
                    autoSyncOnSave = autoSyncOnSave,
                    customCertificate = cleanCertificate,
                )
                status.value = status.value.copy(
                    configured = true,
                    remoteUrl = url,
                    branch = branchName,
                    authType = authType,
                    username = cleanUser,
                    authorName = cleanAuthor,
                    commitMessage = cleanCommitMessage,
                    hasSecret = !effectiveSecret.isNullOrBlank(),
                    hasCustomCertificate = cleanCertificate.isNotBlank(),
                    autoSyncOnSave = autoSyncOnSave,
                    phase = GitSyncPhase.SYNCING,
                    error = null,
                    lastSyncAt = if (shouldResetRepo) null else status.value.lastSyncAt,
                    lastMessage = if (shouldResetRepo) null else status.value.lastMessage,
                )
                git.init(branchName, identityName(config), identityEmail(config))
                git.configureRemote(url, branchName)
                if (autoSyncOnSave) {
                    try {
                        runSyncLocked(config)
                    } catch (_: GitException) {
                        // Saved; a sync failure belongs to the status card, not the config form.
                    }
                } else {
                    publish(config, GitSyncPhase.IDLE, message = "配置已保存，点击立即同步开始同步")
                }
            }
        }
    }

    suspend fun disconnect() {
        repoLock.mutex.withLock {
            withContext(io) {
                git.deinit()
                credentials.clear()
                GitTlsTrust.apply("")
                status.value = GitSyncStatus()
            }
        }
    }

    /**
     * Checks that the remote is reachable and credentials work. Returns the remote branch names
     * (short names, empty for an empty repository). A null [secret] reuses the saved secret when
     * editing with the same auth type.
     */
    suspend fun testConnection(
        remoteUrl: String,
        authType: GitAuthType,
        username: String,
        secret: String?,
        customCertificate: String = "",
    ): Result<List<String>> = runCatching {
        val url = normalizeUrl(remoteUrl)
        val cleanUser = if (authType == GitAuthType.BASIC) normalizeUsername(username) else ""
        val cleanCertificate = normalizeCertificate(customCertificate)
        val providedSecret = secret?.trim()?.takeIf { it.isNotBlank() }
        val effectiveSecret = providedSecret
            ?: credentials.current()
                ?.takeIf { it.authType == authType }
                ?.secret
                ?.takeIf { it.isNotBlank() }
            ?: throw GitException(
                if (authType == GitAuthType.BASIC) "请输入密码" else "请输入访问令牌",
            )
        val credential = GitConfig(
            remoteUrl = url,
            branch = GitManager.DEFAULT_BRANCH,
            authType = authType,
            username = cleanUser,
            secret = effectiveSecret,
        ).gitCredential()
        withContext(io) {
            val previousCertificate = credentials.current()?.customCertificate.orEmpty()
            try {
                GitTlsTrust.apply(cleanCertificate)
                git.remoteHeads(url, credential)
                    .keys
                    .filter { it.startsWith("refs/heads/") }
                    .map { it.removePrefix("refs/heads/") }
                    .distinct()
                    .sorted()
            } finally {
                // 测试未保存时恢复当前已保存配置对应的证书信任状态
                try {
                    GitTlsTrust.apply(previousCertificate)
                } catch (_: Exception) {
                    // 恢复失败不影响本次测试结果
                }
            }
        }
    }

    suspend fun sync(): Result<Unit> = runCatching {
        val config = requireConfig()
        // 立即广播同步中状态，让顶栏/设置页的加载动画马上显示
        status.value = status.value.copy(phase = GitSyncPhase.SYNCING, error = null)
        repoLock.mutex.withLock {
            withContext(io) {
                ensureRecovered()
                runSyncLocked(config)
            }
        }
    }

    suspend fun resolve(path: String, keepLocal: Boolean): Result<Unit> = runCatching {
        val config = requireConfig()
        repoLock.mutex.withLock {
            withContext(io) {
                git.resolveWithSide(
                    path = path,
                    side = if (keepLocal) ConflictSide.OURS else ConflictSide.THEIRS,
                )
                noteChangeNotifier.notifyChanged()
                publish(config, GitSyncPhase.CONFLICT)
            }
        }
    }

    suspend fun markResolved(path: String): Result<Unit> = runCatching {
        requireConfig()
        repoLock.mutex.withLock {
            withContext(io) { git.markResolved(path) }
        }
        refreshStatus()
    }

    suspend fun completeMerge(): Result<Unit> = runCatching {
        val config = requireConfig()
        repoLock.mutex.withLock {
            withContext(io) {
                git.completeMerge(MERGE_COMMIT_MESSAGE)
                noteChangeNotifier.notifyChanged()
                runSyncLocked(config)
            }
        }
    }

    suspend fun abortMerge(): Result<Unit> = runCatching {
        val config = requireConfig()
        repoLock.mutex.withLock {
            withContext(io) {
                git.abortMerge()
                noteChangeNotifier.notifyChanged()
                publish(config, GitSyncPhase.IDLE, message = "已放弃合并")
            }
        }
    }

    suspend fun adoptRemote(): Result<Unit> = runCatching {
        val config = requireConfig()
        repoLock.mutex.withLock {
            withContext(io) {
                GitTlsTrust.apply(config.customCertificate)
                git.adoptRemote(config.branch, config.gitCredential())
                credentials.setLastSync(System.currentTimeMillis(), "已采用远端版本")
                noteChangeNotifier.notifyChanged()
                publish(config, GitSyncPhase.IDLE, message = "已采用远端版本")
            }
        }
    }

    suspend fun adoptLocal(): Result<Unit> = runCatching {
        val config = requireConfig()
        repoLock.mutex.withLock {
            withContext(io) {
                GitTlsTrust.apply(config.customCertificate)
                git.init(config.branch, identityName(config), identityEmail(config))
                git.configureRemote(config.remoteUrl, config.branch)
                git.commitAll(config.commitMessage)
                git.adoptLocal(config.branch, config.gitCredential())
                credentials.setLastSync(System.currentTimeMillis(), "已用本地笔记覆盖远端")
                publish(config, GitSyncPhase.IDLE, message = "已用本地笔记覆盖远端")
            }
        }
    }

    /** The sync sequence. Must be called with [RepoLock] held on the IO dispatcher. */
    private suspend fun runSyncLocked(config: GitConfig) {
        if (status.value.phase != GitSyncPhase.SYNCING) {
            status.value = status.value.copy(phase = GitSyncPhase.SYNCING, error = null)
        }
        try {
            GitTlsTrust.apply(config.customCertificate)
            // 合并冲突只能由用户在冲突页显式处理（保留某一方、手动编辑后标记、完成或放弃）。
            // 如果在冲突未完成时继续走下面的 commitAll → fetch → merge → push，
            // commitAll 会暂存冲突文件并自动提交，等于静默替用户“解决”了冲突，必须在这里拦截。
            val existing = git.status(config.branch)
            if (existing.mergeInProgress || existing.conflictCount > 0) {
                val summary = if (existing.conflictCount > 0) {
                    "有 ${existing.conflictCount} 个冲突待解决"
                } else {
                    "合并尚未完成，请完成合并或放弃合并"
                }
                publish(config, GitSyncPhase.CONFLICT, message = summary)
                return
            }
            git.init(config.branch, identityName(config), identityEmail(config))
            git.configureRemote(config.remoteUrl, config.branch)
            git.commitAll(config.commitMessage)
            val credential = config.gitCredential()
            git.fetch(config.branch, credential)

            // Nothing on the remote branch yet: publish the local notes as the first commit, or,
            // when there are no local notes either, treat the connection as ready.
            if (!git.hasLocalCommit()) {
                if (git.hasRemoteRef(config.branch)) {
                    git.adoptRemote(config.branch, credential)
                    finishSuccess(config, "已拉取远端笔记")
                } else {
                    finishSuccess(config, "已连接，本地暂无笔记")
                }
                return
            }

            if (!git.hasRemoteRef(config.branch)) {
                if (git.push(config.branch, credential) != PushOutcome.OK) {
                    throw GitException("推送被拒绝，请检查仓库权限")
                }
                finishSuccess(config, "已上传本地笔记")
                return
            }

            var attempts = 0
            while (true) {
                attempts++
                when (git.merge(config.branch)) {
                    MergeOutcome.UP_TO_DATE,
                    MergeOutcome.FAST_FORWARD,
                    MergeOutcome.MERGED,
                    -> {
                        val pushed = git.push(config.branch, credential)
                        if (pushed == PushOutcome.OK) {
                            finishSuccess(config, "同步完成")
                            return
                        }
                        if (attempts >= MAX_SYNC_ATTEMPTS) {
                            throw GitException("推送被拒绝：远端有新的提交")
                        }
                        git.fetch(config.branch, credential)
                    }

                    MergeOutcome.CONFLICT -> {
                        val count = git.listConflicts().size
                        val summary = "有 $count 个冲突待解决"
                        credentials.setLastSync(System.currentTimeMillis(), summary)
                        publish(config, GitSyncPhase.CONFLICT, message = summary)
                        return
                    }

                    MergeOutcome.UNRELATED_HISTORIES -> {
                        credentials.setLastSync(System.currentTimeMillis(), UNRELATED_MESSAGE)
                        publish(config, GitSyncPhase.UNRELATED_HISTORIES, message = UNRELATED_MESSAGE)
                        return
                    }
                }
            }
        } catch (e: Exception) {
            val message = e.message ?: "同步失败"
            publish(config, GitSyncPhase.ERROR, error = message)
            throw if (e is GitException) e else GitException(message, e)
        }
    }

    private suspend fun finishSuccess(config: GitConfig, message: String) {
        credentials.setLastSync(System.currentTimeMillis(), message)
        noteChangeNotifier.notifyChanged()
        publish(config, GitSyncPhase.IDLE, message = message)
    }

    /** Recomputes the observable status from disk. Must be called on the IO dispatcher. */
    private suspend fun publish(
        config: GitConfig,
        phase: GitSyncPhase,
        error: String? = null,
        message: String? = null,
    ): Unit = withContext(io) {
        val snapshot = runCatching { git.status(config.branch) }.getOrNull()
        val conflicts = runCatching { git.listConflicts() }.getOrDefault(emptyList())
            .map { GitConflictItem(it.path, it.kind.toDomain()) }
        val last = credentials.lastSync()

        val effectivePhase = when {
            snapshot?.mergeInProgress == true || conflicts.isNotEmpty() -> GitSyncPhase.CONFLICT
            phase == GitSyncPhase.SYNCING -> GitSyncPhase.SYNCING
            else -> phase
        }

        status.value = GitSyncStatus(
            configured = true,
            remoteUrl = config.remoteUrl,
            branch = config.branch,
            authType = config.authType,
            username = config.username,
            authorName = config.authorName,
            commitMessage = config.commitMessage,
            hasSecret = !config.secret.isNullOrBlank(),
            hasCustomCertificate = config.customCertificate.isNotBlank(),
            autoSyncOnSave = config.autoSyncOnSave,
            phase = effectivePhase,
            ahead = snapshot?.ahead ?: 0,
            behind = snapshot?.behind ?: 0,
            dirty = snapshot?.dirty ?: false,
            mergeInProgress = snapshot?.mergeInProgress ?: false,
            conflicts = conflicts,
            lastSyncAt = last.first ?: status.value.lastSyncAt,
            lastMessage = message ?: last.second ?: status.value.lastMessage,
            error = error,
        )
    }

    private fun requireConfig(): GitConfig {
        val config = credentials.current() ?: throw GitException("尚未配置 Git 同步")
        if (config.gitCredential().isNullOrBlank()) {
            throw GitException(
                if (config.authType == GitAuthType.BASIC) {
                    "Git 凭据已失效，请重新输入密码"
                } else {
                    "Git 凭据已失效，请重新输入访问令牌"
                },
            )
        }
        return config
    }

    private fun normalizeUrl(raw: String): String {
        val url = raw.trim()
        if (url.isEmpty()) throw GitException("请输入仓库地址")
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            throw GitException("仓库地址需要以 https:// 或 http:// 开头")
        }
        return url
    }

    private fun normalizeUsername(raw: String): String {
        val user = raw.trim()
        if (user.isEmpty()) throw GitException("请输入用户名")
        if (user.contains(':')) throw GitException("用户名不能包含冒号")
        if (user.length > 120) throw GitException("用户名过长")
        return user
    }

    private fun normalizeBranch(raw: String): String {
        val branch = raw.trim().ifBlank { GitManager.DEFAULT_BRANCH }
        val valid = branch.length <= 120 &&
            branch.matches(Regex("^[A-Za-z0-9._/-]+$")) &&
            !branch.contains("..") &&
            !branch.startsWith('-') &&
            !branch.startsWith('/') &&
            !branch.endsWith('/') &&
            !branch.endsWith('.')
        if (!valid) throw GitException("分支名不合法：$branch")
        return branch
    }

    private fun normalizeAuthorName(raw: String): String {
        val author = raw.trim()
        if (author.contains('@') || author.contains('<') || author.contains('>')) {
            throw GitException("账号不能包含 @、< 或 >")
        }
        if (author.length > 60) throw GitException("账号过长")
        return author
    }

    /** 默认 commit 信息：留空回退默认值，超长截断到合理长度并去除多余空白。 */
    private fun normalizeCommitMessage(raw: String): String {
        val message = raw.trim().ifEmpty { DEFAULT_COMMIT_MESSAGE }
        if (message.length > 200) throw GitException("提交信息过长（最多 200 个字符）")
        return message
    }

    /** 校验 HTTPS 自签证书（PEM）。留空表示使用系统默认信任列表。 */
    private fun normalizeCertificate(raw: String): String = GitTlsTrust.normalize(raw)

    /**
     * 提交人身份名称：账号（[GitConfig.authorName]）不为空时使用该账号，
     * 为空时回退为提交人邮箱。
     */
    private fun identityName(config: GitConfig): String = config.authorName.ifBlank { identityEmail(config) }

    /** 提交人邮箱：账号密码方式下用户名为邮箱时使用该邮箱，否则使用默认邮箱。 */
    private fun identityEmail(config: GitConfig): String =
        if (config.authType == GitAuthType.BASIC && config.username.contains('@')) {
            config.username.trim()
        } else {
            GitManager.DEFAULT_IDENTITY_EMAIL
        }

    private fun ConflictKind.toDomain(): GitConflictKind = when (this) {
        ConflictKind.TEXT -> GitConflictKind.TEXT
        ConflictKind.BINARY -> GitConflictKind.BINARY
        ConflictKind.DELETED_LOCAL -> GitConflictKind.DELETED_LOCAL
        ConflictKind.DELETED_REMOTE -> GitConflictKind.DELETED_REMOTE
    }

    companion object {
        private const val MERGE_COMMIT_MESSAGE = "合并远端更改"
        private const val MAX_SYNC_ATTEMPTS = 2
        const val UNRELATED_MESSAGE = "本地与远端提交历史无关，请选择「采用远端版本」或「以本地为准」"
    }
}
