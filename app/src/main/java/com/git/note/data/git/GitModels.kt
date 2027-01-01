package com.git.note.data.git

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex

/** 同步时自动提交使用的默认 commit 信息 */
const val DEFAULT_COMMIT_MESSAGE = "同步本地更改"

/** How the app authenticates against the git remote. */
enum class GitAuthType(val label: String) {
    /** HTTP Basic: username + password. */
    BASIC("账号密码"),

    /** Personal access token. */
    TOKEN("访问令牌"),
}

/** Where the sync flow currently stands. */
enum class GitSyncPhase {
    NOT_CONFIGURED,
    IDLE,
    SYNCING,
    /** A merge stopped on conflicts waiting for the user. */
    CONFLICT,
    /** Local and remote histories share no common ancestor; the user must pick a side. */
    UNRELATED_HISTORIES,
    ERROR,
}

enum class GitConflictKind { TEXT, BINARY, DELETED_LOCAL, DELETED_REMOTE }

data class GitConflictItem(
    val path: String,
    val kind: GitConflictKind,
) {
    val canEditInPlace: Boolean get() = kind == GitConflictKind.TEXT
}

data class GitSyncStatus(
    val configured: Boolean = false,
    val remoteUrl: String = "",
    val branch: String = GitManager.DEFAULT_BRANCH,
    val authType: GitAuthType = GitAuthType.TOKEN,
    val username: String = "",
    /** 提交人账号（可选）；为空时提交人身份回退为邮箱 */
    val authorName: String = "",
    /** 默认 commit 信息（可在连接时修改） */
    val commitMessage: String = DEFAULT_COMMIT_MESSAGE,
    val hasSecret: Boolean = false,
    /** 是否配置了 HTTPS 自签证书 */
    val hasCustomCertificate: Boolean = false,
    val autoSyncOnSave: Boolean = true,
    val phase: GitSyncPhase = GitSyncPhase.NOT_CONFIGURED,
    val ahead: Int = 0,
    val behind: Int = 0,
    val dirty: Boolean = false,
    val mergeInProgress: Boolean = false,
    val conflicts: List<GitConflictItem> = emptyList(),
    val lastSyncAt: Long? = null,
    val lastMessage: String? = null,
    val error: String? = null,
) {
    val conflictCount: Int get() = conflicts.size
    val canCompleteMerge: Boolean get() = mergeInProgress && conflicts.isEmpty()
}

/** Saved remote configuration. [secret] is the password or access token, decrypted only in memory. */
data class GitConfig(
    val remoteUrl: String,
    val branch: String,
    val authType: GitAuthType = GitAuthType.TOKEN,
    val username: String = "",
    val secret: String? = null,
    /** 提交人账号（可选）；为空时提交人身份回退为邮箱 */
    val authorName: String = "",
    /** 默认 commit 信息（可在连接时修改） */
    val commitMessage: String = DEFAULT_COMMIT_MESSAGE,
    /** HTTPS 自签证书（PEM 文本，可选） */
    val customCertificate: String = "",
    val autoSyncOnSave: Boolean = true,
) {
    /**
     * The credential string accepted by [GitManager]: `username:password` for Basic,
     * the raw token for Token auth. Null when the secret is missing (for example after the
     * Android Keystore key is lost), which forces the user to enter it again.
     */
    fun gitCredential(): String? = when (authType) {
        GitAuthType.BASIC -> if (secret.isNullOrBlank()) null else "$username:$secret"
        GitAuthType.TOKEN -> secret?.takeIf { it.isNotBlank() }
    }
}

/** Serialises every write into the notes work tree between note editing and git sync. */
class RepoLock {
    val mutex = Mutex()
}

/** Lets the repository sync notify open screens (the note list) that files may have changed. */
class NoteChangeNotifier {
    private val _changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val changes = _changes.asSharedFlow()

    fun notifyChanged() {
        _changes.tryEmit(Unit)
    }
}
