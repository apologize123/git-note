package com.git.note.data.git

import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Date
import java.util.TimeZone
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.MergeResult
import org.eclipse.jgit.api.ResetCommand
import org.eclipse.jgit.api.TransportCommand
import org.eclipse.jgit.lib.CommitBuilder
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.lib.RefUpdate
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.lib.RepositoryState
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.revwalk.RevWalkUtils
import org.eclipse.jgit.transport.PushResult
import org.eclipse.jgit.transport.RefSpec
import org.eclipse.jgit.transport.RemoteRefUpdate
import org.eclipse.jgit.transport.TransportHttp
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider

/** A git failure with a message fit to show the user. */
class GitException(message: String, cause: Throwable? = null) : Exception(message, cause)

enum class MergeOutcome { UP_TO_DATE, FAST_FORWARD, MERGED, CONFLICT, UNRELATED_HISTORIES }

enum class PushOutcome { OK, REJECTED_NON_FAST_FORWARD }

enum class ConflictKind { TEXT, BINARY, DELETED_LOCAL, DELETED_REMOTE }

data class GitConflict(val path: String, val kind: ConflictKind)

data class GitStatusSnapshot(
    val initialized: Boolean = false,
    val branch: String = GitManager.DEFAULT_BRANCH,
    val ahead: Int = 0,
    val behind: Int = 0,
    val dirty: Boolean = false,
    val mergeInProgress: Boolean = false,
    val conflictCount: Int = 0,
)

/** Which side of a conflict to keep. */
enum class ConflictSide { OURS, THEIRS }

/**
 * The JGit calls the app needs, in one place, on the private repository directory.
 *
 * Deliberately synchronous and free of Android types so the whole git flow can be exercised in JVM
 * tests against temporary repositories and a local bare remote. Callers (the sync repository) wrap
 * these in the IO dispatcher and the shared repository lock.
 *
 * Single branch by construction: fetch, merge and push all take the branch name and address
 * `refs/remotes/origin/<branch>` / `refs/heads/<branch>` explicitly rather than relying on
 * whatever HEAD happens to point at.
 */
class GitManager(
    private val rootDir: File
) {

    private val root: File get() = rootDir.also { it.mkdirs() }
    private val gitDir: File get() = File(root, GIT_DIR)

    fun isInitialized(): Boolean = gitDir.isDirectory

    /** Whether the last fetch left a remote-tracking branch for [branch]. Makes no network call. */
    fun hasRemoteRef(branch: String): Boolean {
        val git = openOrNull() ?: return false
        return try {
            git.repository.resolve(remoteRef(branch)) != null
        } finally {
            git.close()
        }
    }

    /** Whether the local repository has at least one commit (`HEAD` resolves). */
    fun hasLocalCommit(): Boolean {
        val git = openOrNull() ?: return false
        return try {
            git.repository.resolve(Constants.HEAD) != null
        } finally {
            git.close()
        }
    }

    /** Removes the git metadata, leaving the notes untouched as plain files. */
    fun deinit() {
        if (gitDir.exists()) gitDir.deleteRecursively()
    }

    /**
     * Clears lock files left behind by a crash. The app is the only process touching this
     * repository, so an `index.lock` at startup cannot belong to a live operation; leaving it
     * would make every later git call fail until the app data is cleared.
     *
     * A leftover `MERGE_HEAD` is deliberately left alone: it is the marker of a merge waiting for
     * the user, and the conflict list is rebuilt from it.
     */
    fun recoverStaleState() {
        if (!isInitialized()) return
        for (name in STALE_LOCKS) {
            val lock = File(gitDir, name)
            if (lock.exists()) lock.delete()
        }
    }

    /**
     * Creates the repository (if needed) on [branch] and records the commit identity.
     * When [authorName] is blank the author identity falls back to [email].
     */
    fun init(branch: String, authorName: String = "", email: String = DEFAULT_IDENTITY_EMAIL) {
        root
        if (!isInitialized()) {
            Git.init().setDirectory(root).setInitialBranch(branch).call().close()
        }
        val git = open()
        try {
            // 兼容历史/外部原因导致本地 HEAD 与配置分支不一致的情况：
            // 把本地仓库切到配置的目标分支，避免推送时本地 refs/heads/<branch> 不存在。
            ensureCurrentBranch(git, branch)
            val config = git.repository.config
            val cleanEmail = email.trim().ifEmpty { DEFAULT_IDENTITY_EMAIL }
            val cleanName = authorName.trim().ifEmpty { cleanEmail }
            config.setString("user", null, "name", cleanName)
            config.setString("user", null, "email", cleanEmail)
            // Notes are plain UTF-8 markdown; never let a host-level `core.autocrlf=true`
            // (common on Windows) rewrite line endings on checkout or produce spurious diffs.
            config.setBoolean("core", null, "autocrlf", false)
            config.setString("http", null, "postBuffer", "1")
            config.save()
            ensureGitIgnore()
        } finally {
            git.close()
        }
    }

    /**
     * Makes sure the repository is on [branch].
     *
     * - already on it: nothing to do;
     * - target branch exists locally: check it out;
     * - target branch missing but HEAD has commits: create it at HEAD and check it out
     *   (keeps history and working tree notes);
     * - unborn repository on another branch name: repoint HEAD at the target branch.
     */
    private fun ensureCurrentBranch(git: Git, branch: String) {
        val repo = git.repository
        val targetRef = "refs/heads/$branch"
        if (repo.fullBranch == targetRef) return

        val targetId = repo.resolve(targetRef)
        val headId = repo.resolve(Constants.HEAD)
        when {
            targetId != null -> git.checkout().setName(branch).call()

            headId != null -> {
                git.branchCreate().setName(branch).setStartPoint(headId.name).call()
                git.checkout().setName(branch).call()
            }

            else -> {
                // Unborn HEAD: just point HEAD at the desired branch ref.
                val update = repo.updateRef(Constants.HEAD)
                update.link(targetRef)
            }
        }
    }

    /** Points `origin` at [url] and records branch tracking for [branch]. */
    fun configureRemote(url: String, branch: String) {
        val git = open()
        try {
            val config = git.repository.config
            config.setString("remote", "origin", "url", url)
            config.setString("remote", "origin", "fetch", "+refs/heads/*:refs/remotes/origin/*")
            config.setString("branch", branch, "remote", "origin")
            config.setString("branch", branch, "merge", "refs/heads/$branch")
            config.setBoolean("core", null, "autocrlf", false)
            applyHttpCompat(config)
            config.save()
        } finally {
            git.close()
        }
    }

    /**
     * Keeps JGit from gzip-compressing smart-HTTP request bodies. Some small self-hosted Git
     * servers (e.g. `gitf`) only understand plain or chunked bodies and reply with an empty 200
     * when they see `Content-Encoding: gzip`. A 1-byte postBuffer pushes JGit's HttpOutputStream
     * straight into its chunked streaming path, which those servers accept.
     */
    private fun applyHttpCompat(config: org.eclipse.jgit.lib.StoredConfig) {
        config.setString("http", null, "postBuffer", "1")
    }

    fun configuredRemoteUrl(): String? = openOrNull()?.let { git ->
        try {
            git.repository.config.getString("remote", "origin", "url")
        } finally {
            git.close()
        }
    }

    fun currentBranch(fallback: String = DEFAULT_BRANCH): String = openOrNull()?.let { git ->
        try {
            git.repository.branch ?: fallback
        } finally {
            git.close()
        }
    } ?: fallback

    /** Stages every change and commits it. Returns `false` when there was nothing to commit. */
    fun commitAll(message: String): Boolean = api("提交失败") {
        val git = open()
        try {
            val repo = git.repository
            val status = git.status().call()
            // 合并冲突/进行中的合并必须由用户在冲突页显式解决并完成合并；
            // 普通 add + commit 会把带冲突标记的工作区文件直接暂存为已解决，绝不能自动发生。
            if (status.conflicting.isNotEmpty()) {
                throw GitException("有 ${status.conflicting.size} 个冲突待解决，无法自动提交")
            }
            if (repo.repositoryState == RepositoryState.MERGING) {
                throw GitException("合并尚未完成，请先解决冲突并完成合并，或放弃合并")
            }
            if (status.isClean && status.untracked.isEmpty()) return@api false
            git.add().addFilepattern(".").call()
            // Deletions are not picked up by a plain add; update mode stages removed files too.
            git.add().setUpdate(true).addFilepattern(".").call()
            val ident = identityOf(git.repository)
            git.commit()
                .setMessage(message)
                .setAuthor(ident)
                .setCommitter(ident)
                .call()
            true
        } finally {
            git.close()
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun fetch(branch: String, token: String?) = api("拉取失败") {
        val git = openOrThrow()
        try {
            // A wildcard refspec tolerates a remote that has no such branch yet (empty repository),
            // where a single-branch refspec fails with "Remote does not have ... available for fetch".
            // Merging and pushing still address only the configured branch.
            val command = git.fetch()
                .setRemote(REMOTE)
                .setRefSpecs(RefSpec("+refs/heads/*:$REMOTE_REF_PREFIX*"))
            applyAuth(command, token).call()
            Unit
        } finally {
            git.close()
        }
    }

    /** A snapshot of the working tree against the last fetched remote branch. Makes no network call. */
    fun status(branch: String): GitStatusSnapshot {
        if (!isInitialized()) return GitStatusSnapshot(initialized = false, branch = branch)
        return api("读取同步状态失败") {
            val git = open()
            try {
                val repo = git.repository
                val status = git.status().call()
                val (ahead, behind) = aheadBehind(repo, branch)
                GitStatusSnapshot(
                    initialized = true,
                    branch = repo.branch ?: branch,
                    ahead = ahead,
                    behind = behind,
                    dirty = !status.isClean || status.untracked.isNotEmpty(),
                    mergeInProgress = repo.repositoryState == RepositoryState.MERGING,
                    conflictCount = status.conflicting.size,
                )
            } finally {
                git.close()
            }
        }
    }

    /** Whether local and remote history share no common ancestor (only possible on first bind). */
    fun unrelatedHistories(branch: String): Boolean {
        val git = openOrNull() ?: return false
        try {
            val repo = git.repository
            val head = repo.resolve(Constants.HEAD) ?: return false
            val remote = repo.resolve(remoteRef(branch)) ?: return false
            return !hasCommonHistory(repo, head, remote)
        } finally {
            git.close()
        }
    }

    /**
     * Merges the fetched remote branch into the current branch.
     *
     * Fast-forward when local is behind; a real (two parent) merge commit when both sides have
     * commits; [MergeOutcome.CONFLICT] leaves the repository in `MERGING` state with conflict markers
     * in the working tree and unmerged entries in the index, for [listConflicts] to report.
     */
    fun merge(branch: String): MergeOutcome = api("合并失败") {
        val git = openOrThrow()
        try {
            val repo = git.repository
            if (repo.repositoryState == RepositoryState.MERGING) {
                throw GitException("已有进行中的合并，请先完成合并或放弃合并")
            }
            val head = repo.resolve(Constants.HEAD) ?: throw GitException("本地还没有提交")
            val remote = repo.resolve(remoteRef(branch)) ?: return@api MergeOutcome.UP_TO_DATE
            if (head == remote) return@api MergeOutcome.UP_TO_DATE

            if (isAncestorOf(repo, remote, head)) return@api MergeOutcome.UP_TO_DATE
            if (!hasCommonHistory(repo, head, remote)) return@api MergeOutcome.UNRELATED_HISTORIES

            val result = git.merge().include(remote).setCommit(true).call()
            if (result.mergeStatus == MergeResult.MergeStatus.CONFLICTING) {
                ensureMergeState(repo, head, remote, branch)
            }
            when (result.mergeStatus) {
                MergeResult.MergeStatus.ALREADY_UP_TO_DATE -> MergeOutcome.UP_TO_DATE
                MergeResult.MergeStatus.FAST_FORWARD -> MergeOutcome.FAST_FORWARD
                MergeResult.MergeStatus.MERGED -> MergeOutcome.MERGED
                MergeResult.MergeStatus.CONFLICTING -> MergeOutcome.CONFLICT
                else -> throw GitException("合并失败：${result.mergeStatus}")
            }
        } finally {
            git.close()
        }
    }

    /** Lists unresolved conflicts with their kind, sorted by path. */
    fun listConflicts(): List<GitConflict> {
        val git = openOrNull() ?: return emptyList()
        try {
            val repo = git.repository
            val conflicting = git.status().call().conflicting
            if (conflicting.isEmpty()) return emptyList()

            val stages = readConflictStages(repo)
            return conflicting.sorted().map { path ->
                val entry = stages[path]
                val kind = when {
                    entry == null -> kindFromWorkingTree(path)
                    entry.ours == null && entry.theirs == null -> ConflictKind.TEXT
                    entry.ours == null -> ConflictKind.DELETED_LOCAL
                    entry.theirs == null -> ConflictKind.DELETED_REMOTE
                    isBinaryBlob(repo, entry.ours) || isBinaryBlob(repo, entry.theirs) ->
                        ConflictKind.BINARY

                    else -> ConflictKind.TEXT
                }
                GitConflict(path, kind)
            }
        } catch (e: GitException) {
            throw e
        } catch (e: Exception) {
            throw GitException("读取冲突失败：${e.message ?: e.javaClass.simpleName}", e)
        } finally {
            git.close()
        }
    }

    /** Resolves one conflicted file by taking the whole local (HEAD) or remote (MERGE_HEAD) version. */
    fun resolveWithSide(path: String, side: ConflictSide) = api("解决冲突失败") {
        val git = openOrThrow()
        try {
            val repo = git.repository
            val ref = if (side == ConflictSide.OURS) Constants.HEAD else MERGE_HEAD
            val blobId = repo.resolve("$ref:$path")
            if (blobId == null) {
                val target = file(path)
                if (target.exists()) target.delete()
                git.add().setUpdate(true).addFilepattern(path).call()
            } else {
                val bytes = repo.open(blobId, Constants.OBJ_BLOB).bytes
                writeBytes(path, bytes)
                git.add().addFilepattern(path).call()
            }
        } finally {
            git.close()
        }
    }

    /** Stages a conflicted file the user fixed by hand (conflict markers removed in the editor). */
    fun markResolved(path: String) = api("标记冲突已解决失败") {
        val git = openOrThrow()
        try {
            if (file(path).exists()) {
                git.add().addFilepattern(path).call()
            } else {
                git.add().setUpdate(true).addFilepattern(path).call()
            }
        } finally {
            git.close()
        }
    }

    /** Throws away an in-progress merge and restores the working tree to the last local commit. */
    fun abortMerge() = api("放弃合并失败") {
        val git = openOrThrow()
        try {
            git.reset().setMode(ResetCommand.ResetType.HARD).setRef(Constants.HEAD).call()
            cleanMergeState(git.repository)
        } finally {
            git.close()
        }
    }

    /**
     * Writes the merge commit once every conflict is staged, with `HEAD` and `MERGE_HEAD` as its
     * two parents, then clears the merge state files.
     *
     * Built by hand rather than through `CommitCommand`, because a merge commit's second parent is
     * the whole point and `MERGE_HEAD` is what carries it.
     */
    fun completeMerge(message: String): ObjectId = api("完成合并失败") {
        val git = openOrThrow()
        try {
            val repo = git.repository
            val remaining = git.status().call().conflicting
            if (remaining.isNotEmpty()) {
                throw GitException("还有 ${remaining.size} 个冲突未解决")
            }
            val headId = repo.resolve(Constants.HEAD) ?: throw GitException("本地还没有提交")
            val mergeHeadId = repo.resolve(MERGE_HEAD) ?: throw GitException("没有进行中的合并")
            val branch = repo.branch ?: throw GitException("无法确定当前分支")

            val inserter = repo.newObjectInserter()
            val commitId: ObjectId
            try {
                val dirCache = repo.lockDirCache()
                val treeId: ObjectId
                try {
                    treeId = dirCache.writeTree(inserter)
                } finally {
                    dirCache.unlock()
                }
                val baseIdent = identityOf(repo)
                val ident = PersonIdent(baseIdent.name, baseIdent.emailAddress, Date(), TimeZone.getDefault())
                val commit = CommitBuilder().apply {
                    setTreeId(treeId)
                    setParentId(headId)
                    setParentId(mergeHeadId)
                    setAuthor(ident)
                    setCommitter(ident)
                    setMessage(message)
                }
                commitId = inserter.insert(commit)
                inserter.flush()
            } finally {
                inserter.close()
            }

            val update = repo.updateRef("refs/heads/$branch")
            update.setNewObjectId(commitId)
            update.setForceUpdate(true)
            update.setRefLogMessage("merge: $message", false)
            val result = update.forceUpdate()
            if (result != RefUpdate.Result.NEW &&
                result != RefUpdate.Result.FAST_FORWARD &&
                result != RefUpdate.Result.FORCED
            ) {
                throw GitException("写入合并提交失败：$result")
            }
            cleanMergeState(repo)
            commitId
        } finally {
            git.close()
        }
    }

    /**
     * Pushes the current branch to `origin`.
     *
     * @return [PushOutcome.REJECTED_NON_FAST_FORWARD] when the remote moved ahead, which the caller
     *   answers by fetching and merging again rather than forcing.
     */
    fun push(branch: String, token: String?, force: Boolean = false): PushOutcome = api("推送失败") {
        val git = openOrThrow()
        try {
            // Fail with an actionable message instead of JGit's raw
            // "Source ref refs/heads/<branch> doesn't resolve to any object".
            if (git.repository.resolve("refs/heads/$branch") == null) {
                throw GitException("本地分支 $branch 尚不存在或未提交，请重新同步或重置仓库后重试")
            }
            val command = git.push()
                .setRemote(REMOTE)
                .setRefSpecs(RefSpec("refs/heads/$branch:refs/heads/$branch"))
            applyAuth(command, token)
            if (force) command.setForce(true)

            val results: Iterable<PushResult> = command.call()
            val target = "refs/heads/$branch"
            for (result in results) {
                for (update in result.remoteUpdates) {
                    if (update.remoteName != target) continue
                    return@api when (update.status) {
                        RemoteRefUpdate.Status.OK, RemoteRefUpdate.Status.UP_TO_DATE -> {
                            updateRemoteTrackingRefAfterPush(git, branch)
                            PushOutcome.OK
                        }

                        // Some lightweight servers (e.g. `gitf`) omit the `report-status`
                        // capability from receive-pack, so JGit can never receive a final status
                        // even though the branch was created. Confirm by reading the remote ref
                        // back instead of reporting a failure for a push that actually landed.
                        RemoteRefUpdate.Status.AWAITING_REPORT -> {
                            val localId = git.repository.resolve(target)?.name
                            val remoteUrl = git.repository.config.getString("remote", REMOTE, "url")
                            val remoteId = remoteUrl?.let { url ->
                                runCatching { remoteHeads(url, token)[target]?.name }.getOrNull()
                            }
                            if (localId != null && localId == remoteId) {
                                updateRemoteTrackingRefAfterPush(git, branch)
                                PushOutcome.OK
                            } else {
                                PushOutcome.REJECTED_NON_FAST_FORWARD
                            }
                        }

                        RemoteRefUpdate.Status.NON_EXISTING,
                        RemoteRefUpdate.Status.REJECTED_NONFASTFORWARD,
                        -> PushOutcome.REJECTED_NON_FAST_FORWARD

                        else -> throw GitException(
                            "推送失败：${update.status}" +
                                update.message?.let { "（$it）" }.orEmpty(),
                        )
                    }
                }
            }
            PushOutcome.OK
        } finally {
            git.close()
        }
    }

    /** Checks credentials and returns the remote's branches (`refs/heads/...` → commit id). */
    fun remoteHeads(url: String, token: String?): Map<String, ObjectId> = api("连接远端失败") {
        val command = Git.lsRemoteRepository().setRemote(url).setHeads(true)
        applyAuth(command, token).call().associate { ref -> ref.name to ref.objectId }
    }

    /**
     * Replaces the local working tree with the remote branch. Used on first bind when the user
     * chooses the remote over their local notes — untracked local files not in the remote are
     * removed, which is why the UI asks for an explicit confirmation first.
     */
    fun adoptRemote(branch: String, token: String?) = api("采用远端版本失败") {
        fetch(branch, token)
        val git = openOrThrow()
        try {
            val repo = git.repository
            val remote = repo.resolve(remoteRef(branch)) ?: throw GitException("远端没有分支 $branch")
            git.reset().setMode(ResetCommand.ResetType.HARD).setRef(remote.name).call()
            git.clean().setCleanDirectories(true).setIgnore(true).call()
        } finally {
            git.close()
        }
    }

    /** Overwrites the remote branch with the local one. Only for the explicit first-bind choice. */
    fun adoptLocal(branch: String, token: String?) = api("以本地为准推送失败") {
        val git = openOrThrow()
        try {
            val command = git.push()
                .setRemote(REMOTE)
                .setRefSpecs(RefSpec("+refs/heads/$branch:refs/heads/$branch"))
                .setForce(true)
            applyAuth(command, token)
            command.call()
            updateRemoteTrackingRefAfterPush(git, branch)
            Unit
        } finally {
            git.close()
        }
    }

    /**
     * JGit's push does not advance `refs/remotes/origin/<branch>` like the Git CLI does.
     * Without this, [status] compares HEAD against the pre-push remote ref and keeps reporting
     * `ahead > 0` until the next fetch, leaving the notes sync button stuck on "待推送" after
     * a successful sync until the user taps sync a second time.
     */
    private fun updateRemoteTrackingRefAfterPush(git: Git, branch: String) {
        val repo = git.repository
        val localId = repo.resolve("refs/heads/$branch") ?: return
        val update = repo.updateRef(remoteRef(branch))
        update.setNewObjectId(localId)
        update.forceUpdate()
    }

    private fun open(): Git = Git.open(root)

    private fun openOrNull(): Git? = if (isInitialized()) runCatching { open() }.getOrNull() else null

    private fun openOrThrow(): Git = openOrNull() ?: throw GitException("尚未初始化 Git 仓库")

    private fun ensureGitIgnore() {
        val ignore = File(root, GIT_IGNORE)
        if (!ignore.exists()) {
            ignore.writeText(".mynote-tmp-*\n")
        }
    }

    /** Converts any JGit/IO failure into a [GitException] carrying a readable prefix. */
    private inline fun <T> api(what: String, block: () -> T): T = try {
        block()
    } catch (e: GitException) {
        throw e
    } catch (e: Exception) {
        val detail = buildString {
            append(e.message ?: e.javaClass.simpleName)
            // JGit often wraps the real cause (DNS, TLS, cleartext policy) in a generic message.
            var cause: Throwable? = e.cause
            var depth = 0
            while (cause != null && cause !== e && depth < 3) {
                val causeMessage = cause.message
                if (!causeMessage.isNullOrBlank() && !contains(causeMessage)) {
                    append("（").append(causeMessage).append("）")
                }
                cause = cause.cause
                depth++
            }
        }
        throw GitException("$what：$detail", e)
    }

    /**
     * Applies the stored secret to a network command.
     *
     * Two forms are accepted:
     * - `username:password` — HTTP Basic auth, used by self-hosted servers such as `gitf`.
     * - a bare access token — sent as `Authorization: Bearer <token>` (required by `gitf`'s
     *   personal access tokens), with a Basic `x-access-token` fallback for hosts like GitHub
     *   that only accept the token as a password.
     */
    private fun <C : TransportCommand<C, *>> applyAuth(command: C, secret: String?): C {
        val raw = secret?.trim().orEmpty()
        if (raw.isEmpty()) return command
        val separator = raw.indexOf(':')
        if (separator > 0) {
            command.setCredentialsProvider(
                UsernamePasswordCredentialsProvider(
                    raw.substring(0, separator),
                    raw.substring(separator + 1),
                ),
            )
            return command
        }
        command.setTransportConfigCallback { transport ->
            if (transport is TransportHttp) {
                transport.setAdditionalHeaders(mapOf("Authorization" to "Bearer $raw"))
            }
        }
        command.setCredentialsProvider(UsernamePasswordCredentialsProvider(TOKEN_USERNAME, raw))
        return command
    }

    private fun remoteRef(branch: String) = "$REMOTE_REF_PREFIX$branch"

    /**
     * Whether [ancestor] is reachable from [descendant] (equality included).
     *
     * JGit 8 no longer exposes `RevWalk.mergeBase`, so the few ancestry questions the sync flow
     * needs are answered directly with [RevWalk.isMergedInto] and a reachability walk.
     */
    private fun isAncestorOf(repo: Repository, ancestor: ObjectId, descendant: ObjectId): Boolean {
        if (ancestor == descendant) return true
        val walk = RevWalk(repo)
        try {
            return walk.isMergedInto(walk.parseCommit(ancestor), walk.parseCommit(descendant))
        } catch (e: Exception) {
            return false
        } finally {
            walk.close()
        }
    }

    /** Whether the two commits share at least one common ancestor. */
    private fun hasCommonHistory(repo: Repository, a: ObjectId, b: ObjectId): Boolean {
        val walk = RevWalk(repo)
        try {
            val aCommit = walk.parseCommit(a)
            val bCommit = walk.parseCommit(b)
            val reachableFromA = HashSet<ObjectId>()
            walk.markStart(aCommit)
            for (commit in walk) reachableFromA.add(commit.id)
            walk.reset()
            walk.markStart(bCommit)
            for (commit in walk) {
                if (commit.id in reachableFromA) return true
            }
            return false
        } catch (e: Exception) {
            return false
        } finally {
            walk.close()
        }
    }

    private fun aheadBehind(repo: Repository, branch: String): Pair<Int, Int> {
        val head = repo.resolve(Constants.HEAD) ?: return 0 to 0
        val remote = repo.resolve(remoteRef(branch)) ?: return 0 to 0
        if (head == remote) return 0 to 0
        if (!hasCommonHistory(repo, head, remote)) return 0 to 0

        val walk = RevWalk(repo)
        try {
            val headCommit = walk.parseCommit(head)
            val remoteCommit = walk.parseCommit(remote)
            val ahead = RevWalkUtils.count(walk, headCommit, remoteCommit)
            val behind = RevWalkUtils.count(walk, remoteCommit, headCommit)
            return ahead to behind
        } catch (e: Exception) {
            return 0 to 0
        } finally {
            walk.close()
        }
    }

    private fun readConflictStages(repo: Repository): Map<String, ConflictStages> {
        return try {
            val dirCache = repo.readDirCache()
            val stages = mutableMapOf<String, ConflictStages>()
            for (index in 0 until dirCache.entryCount) {
                val entry = dirCache.getEntry(index)
                if (entry.stage == 0) continue
                val path = entry.pathString
                val current = stages.getOrPut(path) { ConflictStages(ours = null, theirs = null) }
                when (entry.stage) {
                    STAGE_OURS -> stages[path] = current.copy(ours = entry.objectId)
                    STAGE_THEIRS -> stages[path] = current.copy(theirs = entry.objectId)
                }
            }
            stages
        } catch (e: Exception) {
            emptyMap()
        }
    }

    /** Fallback when the index carries no stage entries: look at the conflicted file on disk. */
    private fun kindFromWorkingTree(path: String): ConflictKind {
        val bytes = readBytes(path, BINARY_SNIFF_BYTES)
            ?: return ConflictKind.TEXT
        return if (looksBinary(bytes)) ConflictKind.BINARY else ConflictKind.TEXT
    }

    private fun isBinaryBlob(repo: Repository, id: ObjectId?): Boolean {
        if (id == null) return false
        return try {
            repo.open(id, Constants.OBJ_BLOB).openStream().use { stream ->
                val buffer = ByteArray(BINARY_SNIFF_BYTES)
                val read = stream.read(buffer)
                read > 0 && looksBinary(buffer.copyOf(read))
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun looksBinary(bytes: ByteArray): Boolean {
        val limit = minOf(bytes.size, BINARY_SNIFF_BYTES)
        for (i in 0 until limit) {
            if (bytes[i].toInt() == 0) return true
        }
        return false
    }

    /** Commit author/committer identity stored in the repository config. */
    private fun identityOf(repo: Repository): PersonIdent {
        val config = repo.config
        val email = config.getString("user", null, "email")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_IDENTITY_EMAIL
        val name = config.getString("user", null, "name")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: email
        return PersonIdent(name, email)
    }

    /** Resolves a repository-relative path inside the notes root. */
    private fun file(path: String): File = File(root, path)

    private fun writeBytes(path: String, bytes: ByteArray) {
        val target = file(path)
        target.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val temp = File(target.parentFile, ".mynote-tmp-${target.name}")
        try {
            FileOutputStream(temp).use { output ->
                output.write(bytes)
                output.flush()
                output.fd.sync()
            }
            try {
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun readBytes(path: String, maxBytes: Int): ByteArray? {
        val source = file(path).takeIf { it.isFile } ?: return null
        return source.inputStream().use { input ->
            val buffer = ByteArray(maxBytes)
            val read = input.read(buffer)
            if (read <= 0) ByteArray(0) else buffer.copyOf(read)
        }
    }

    /**
     * Makes sure the merge state files git uses to resume a conflict exist.
     *
     * JGit writes them for a stopped merge, but the merge commit and the "merge in progress" state
     * both hinge on `MERGE_HEAD`; writing it defensively costs nothing and turns a possible library
     * version difference into a working merge.
     */
    private fun ensureMergeState(
        repo: Repository,
        headId: ObjectId,
        remoteId: ObjectId,
        branch: String,
    ) {
        val dir = repo.directory
        val mergeHead = File(dir, MERGE_HEAD)
        if (!mergeHead.exists()) mergeHead.writeText("${remoteId.name}\n")
        val origHead = File(dir, "ORIG_HEAD")
        if (!origHead.exists()) origHead.writeText("${headId.name}\n")
        val mergeMsg = File(dir, "MERGE_MSG")
        if (!mergeMsg.exists()) mergeMsg.writeText("Merge branch '$branch'\n")
    }

    private fun cleanMergeState(repo: Repository) {
        File(repo.directory, MERGE_HEAD).delete()
        File(repo.directory, "MERGE_MSG").delete()
        File(repo.directory, "MERGE_MODE").delete()
    }

    private data class ConflictStages(val ours: ObjectId?, val theirs: ObjectId?)

    companion object {
        const val DEFAULT_BRANCH = "main"
        const val DEFAULT_IDENTITY_EMAIL = "gitnote@local"

        private const val REMOTE = "origin"
        private const val REMOTE_REF_PREFIX = "refs/remotes/origin/"
        private const val MERGE_HEAD = "MERGE_HEAD"
        private const val GIT_DIR = ".git"
        private const val GIT_IGNORE = ".gitignore"
        private val STALE_LOCKS = listOf("index.lock", "HEAD.lock", "config.lock", "refs.lock")
        private const val IDENTITY_NAME = "GitNote"
        private const val IDENTITY_EMAIL = "gitnote@local"
        /** GitHub accepts a PAT as the password with any username; this is its documented convention. */
        private const val TOKEN_USERNAME = "x-access-token"
        private const val BINARY_SNIFF_BYTES = 8000
        private const val STAGE_OURS = 2
        private const val STAGE_THEIRS = 3
    }
}


