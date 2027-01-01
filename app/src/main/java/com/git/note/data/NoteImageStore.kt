package com.git.note.data

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 笔记图片仓库：把用户从本机选择的图片复制到笔记根目录下的图片资源目录（默认 filesDir/notes/media），
 * 并在 Markdown 中引用为相对路径 `<图片目录>/<文件名>`。
 */
class NoteImageStore(
    private val rootDir: File,
    private val contentResolver: ContentResolver,
    private val editorPreferences: EditorPreferences
) {

    private val notesRoot: File
        get() = rootDir.also { it.mkdirs() }

    private fun currentImageDir(): String =
        editorPreferences.settings.value.imageDir
            .takeIf { EditorSettings.isValidImageDirName(it) }
            ?: MEDIA_DIR

    /** 导入一张本机图片，返回可写入 Markdown 的相对路径（如 `media/img_173...jpg`）。 */
    suspend fun importImage(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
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
            val file = File(mediaDir, "img_${System.currentTimeMillis()}.$ext")
            val input = contentResolver.openInputStream(uri) ?: error("无法读取所选图片")
            input.use { source ->
                file.outputStream().use { target -> source.copyTo(target) }
            }
            check(file.length() > 0L) { "所选图片为空" }
            "$imageDirName/${file.name}"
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
