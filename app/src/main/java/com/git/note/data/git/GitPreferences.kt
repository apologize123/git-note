package com.git.note.data.git

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists the git remote settings.
 *
 * The remote URL, branch, auth type and username are ordinary preferences. The password / access
 * token is not: it is encrypted with an AES-256/GCM key held in the Android Keystore
 * (non-exportable) and only the ciphertext is written to SharedPreferences. Losing the key (for
 * example a backup restored onto another device) simply means the secret reads back as absent and
 * has to be entered again.
 */
class GitPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())

    /** Current saved configuration, or null when no remote has been configured. */
    val config: StateFlow<GitConfig?> = _config.asStateFlow()

    fun current(): GitConfig? = _config.value

    fun save(
        remoteUrl: String,
        branch: String,
        authType: GitAuthType,
        username: String,
        authorName: String,
        commitMessage: String,
        secret: String?,
        autoSyncOnSave: Boolean,
        customCertificate: String = "",
    ) {
        val cleanSecret = secret?.trim()?.takeIf { it.isNotBlank() }
        val cleanUser = if (authType == GitAuthType.BASIC) username.trim() else ""
        val cleanAuthor = authorName.trim()
        val cleanCommitMessage = commitMessage.trim().ifEmpty { DEFAULT_COMMIT_MESSAGE }
        val encrypted = cleanSecret?.let(SecretCipher::encrypt)
        prefs.edit {
            putString(KEY_REMOTE_URL, remoteUrl)
            putString(KEY_BRANCH, branch)
            putString(KEY_AUTH_TYPE, authType.name)
            putString(KEY_USERNAME, cleanUser)
            putString(KEY_AUTHOR_NAME, cleanAuthor)
            putString(KEY_COMMIT_MESSAGE, cleanCommitMessage)
            putString(KEY_CUSTOM_CERTIFICATE, customCertificate.trim())
            putBoolean(KEY_AUTO_SYNC, autoSyncOnSave)
            if (encrypted == null) remove(KEY_SECRET_ENCRYPTED) else putString(KEY_SECRET_ENCRYPTED, encrypted)
        }
        _config.value = loadConfig()
    }

    fun clear() {
        prefs.edit {
            remove(KEY_REMOTE_URL)
            remove(KEY_BRANCH)
            remove(KEY_AUTH_TYPE)
            remove(KEY_USERNAME)
            remove(KEY_AUTHOR_NAME)
            remove(KEY_COMMIT_MESSAGE)
            remove(KEY_CUSTOM_CERTIFICATE)
            remove(KEY_SECRET_ENCRYPTED)
            remove(KEY_AUTO_SYNC)
            remove(KEY_LAST_SYNC_AT)
            remove(KEY_LAST_MESSAGE)
        }
        _config.value = null
    }

    fun lastSync(): Pair<Long?, String?> =
        prefs.getString(KEY_LAST_SYNC_AT, null)?.toLongOrNull() to
            prefs.getString(KEY_LAST_MESSAGE, null)

    fun setLastSync(at: Long, message: String?) {
        prefs.edit {
            putString(KEY_LAST_SYNC_AT, at.toString())
            if (message == null) remove(KEY_LAST_MESSAGE) else putString(KEY_LAST_MESSAGE, message)
        }
    }

    /** 切换分支/重建本地仓库后清除旧分支的同步记录，避免旧“同步完成”状态被误用。 */
    fun clearLastSync() {
        prefs.edit {
            remove(KEY_LAST_SYNC_AT)
            remove(KEY_LAST_MESSAGE)
        }
    }

    private fun loadConfig(): GitConfig? {
        val url = prefs.getString(KEY_REMOTE_URL, null)?.takeIf { it.isNotBlank() } ?: return null
        val branch = prefs.getString(KEY_BRANCH, null)?.takeIf { it.isNotBlank() }
            ?: GitManager.DEFAULT_BRANCH
        val authType = prefs.getString(KEY_AUTH_TYPE, null)
            ?.let { key -> GitAuthType.entries.firstOrNull { it.name == key } }
            ?: GitAuthType.TOKEN
        val username = prefs.getString(KEY_USERNAME, null).orEmpty()
        val authorName = prefs.getString(KEY_AUTHOR_NAME, null).orEmpty()
        val commitMessage = prefs.getString(KEY_COMMIT_MESSAGE, null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_COMMIT_MESSAGE
        val secret = prefs.getString(KEY_SECRET_ENCRYPTED, null)?.let(SecretCipher::decrypt)
        return GitConfig(
            remoteUrl = url,
            branch = branch,
            authType = authType,
            username = username,
            secret = secret?.takeIf { it.isNotBlank() },
            authorName = authorName,
            commitMessage = commitMessage,
            customCertificate = prefs.getString(KEY_CUSTOM_CERTIFICATE, null).orEmpty(),
            autoSyncOnSave = prefs.getBoolean(KEY_AUTO_SYNC, true),
        )
    }

    private companion object {
        const val PREFS_NAME = "git_preferences"
        const val KEY_REMOTE_URL = "remote_url"
        const val KEY_BRANCH = "branch"
        const val KEY_AUTH_TYPE = "auth_type"
        const val KEY_USERNAME = "username"
        const val KEY_AUTHOR_NAME = "author_name"
        const val KEY_COMMIT_MESSAGE = "commit_message"
        const val KEY_CUSTOM_CERTIFICATE = "custom_certificate"
        const val KEY_SECRET_ENCRYPTED = "secret_encrypted"
        const val KEY_AUTO_SYNC = "auto_sync_on_save"
        const val KEY_LAST_SYNC_AT = "last_sync_at"
        const val KEY_LAST_MESSAGE = "last_message"
    }
}

/** AES-256/GCM encryption backed by a Keystore key that never leaves the keystore. */
private object SecretCipher {

    private const val ALIAS = "git_note_git_secret"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_LENGTH = 12
    private const val TAG_LENGTH_BITS = 128

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cipher.iv + encrypted)
    }

    fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.getDecoder().decode(encoded)
        if (combined.size <= IV_LENGTH) return null
        val iv = combined.copyOfRange(0, IV_LENGTH)
        val ciphertext = combined.copyOfRange(IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }
}
