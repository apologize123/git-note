package com.git.note.data

import android.content.ContentResolver
import android.net.Uri
import com.git.note.data.git.RepoLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * 笔记图片仓库：把用户从本机选择的图片复制到笔记根目录下的图片资源目录（默认 filesDir/notes/media），
 * 并在 Markdown 中引用为相对路径 `<图片目录>/<文件名>`。
 */
class NoteImageStore(
    private val rootDir: File,
    private val contentResolver: ContentResolver,
    private val editorPreferences: EditorPreferences,
    private val repoLock: RepoLock,
) {

    private val notesRoot: File
        get() = rootDir.canonicalFile.also { it.mkdirs() }

    private fun currentImageDir(): String =
        editorPreferences.settings.value.imageDir
            .takeIf { EditorSettings.isValidImageDirName(it) }
            ?: MEDIA_DIR

    /** 导入一张本机图片，返回可写入 Markdown 的相对路径（如 `media/img_173...jpg`）。 */
    suspend fun importImage(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        repoLock.mutex.withLock {
            runCatching {
                val ext = when (contentResolver.getType(uri)?.lowercase()) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    "image/gif" -> "gif"
                    else -> "jpg"
                }
                val imageDirName = currentImageDir()
                val mediaDir = File(notesRoot, imageDirName)
                check(mediaDir.exists() || mediaDir.mkdirs()) { "创建图片目录失败" }
                val input = contentResolver.openInputStream(uri) ?: error("无法读取所选图片")
                val file = writeImportedImage(mediaDir, ext, input)
                "$imageDirName/${file.name}"
            }
        }
    }

    /**
     * 将 Markdown 中的图片链接解析为 notes 根目录内的本地文件；
     * 网络地址、不存在或越出 notes 目录的路径返回 null。
     */
    fun resolveLocalFile(link: String): File? {
        val raw = link.trim()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("data:")) return null

        val root = notesRoot.canonicalFile
        return runCatching {
            val file = when {
                lower.startsWith("file://") -> File(Uri.parse(raw).path ?: return null)
                raw.startsWith("/") -> File(raw)
                else -> File(root, raw.removePrefix("./"))
            }.canonicalFile
            check(file.path.startsWith(root.path + File.separator)) { "图片路径越界" }
            file.takeIf { it.isFile }
        }.getOrNull()
    }

    companion object {
        /** 默认图片资源目录名（不对抽屉展示为文件夹） */
        const val MEDIA_DIR = "media"
    }
}

/**
 * 将图片流写入 [mediaDir]：先写同目录 `.mynote-tmp-*` 临时文件并 fsync，
 * 校验非空后再原子 rename 为唯一目标文件；失败或空流时清理临时文件，不留下半写入/0 字节目标。
 * 调用方必须持有共享的 RepoLock。
 */
internal fun writeImportedImage(mediaDir: File, ext: String, input: InputStream): File {
    val stamp = System.currentTimeMillis()
    var file = File(mediaDir, "img_$stamp.$ext")
    var suffix = 1
    while (file.exists()) {
        file = File(mediaDir, "img_${stamp}_$suffix.$ext")
        suffix++
    }
    val temp = File(mediaDir, ".mynote-tmp-${file.name}")
    try {
        input.use { source ->
            FileOutputStream(temp).use { target ->
                source.copyTo(target)
                target.flush()
                target.fd.sync()
            }
        }
        check(temp.length() > 0L) { "所选图片为空" }
        try {
            Files.move(
                temp.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), file.toPath())
        }
        return file
    } finally {
        if (temp.exists()) temp.delete()
    }
}
