package com.git.note.data

import com.git.note.data.git.RepoLock
import com.git.note.data.local.NoteDao
import com.git.note.data.local.NoteEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 笔记搜索索引仓库：负责将 Markdown 文件同步到 Room，并基于 LIKE 查询构造搜索结果与高亮位置。
 * 文件系统是最终数据源，数据库丢失或升级后可通过 [rebuildFromDisk] 全量重建。
 */
class NoteIndexRepository(
    private val rootDir: File,
    private val dao: NoteDao,
    private val repoLock: RepoLock,
    private val preferences: SearchIndexPreferences
) {

    private val notesRoot: File
        get() = rootDir.also { it.mkdirs() }

    private val _status = MutableStateFlow(IndexStatus(lastRebuiltAt = preferences.lastRebuiltAt()))

    /** 索引状态（供设置页展示：数量、是否过期、重建中、上次重建时间/错误）。 */
    val statusFlow: StateFlow<IndexStatus> = _status.asStateFlow()

    /**
     * 应用启动时调用：按设置决定是否自动全量重建；否则做一次增量同步。
     */
    suspend fun onAppStart() {
        val settings = preferences.settings.value
        if (settings.autoRebuildEnabled) {
            when (settings.autoRebuildTiming) {
                AutoRebuildTiming.APP_START -> {
                    rebuildFromDisk()
                    return
                }

                AutoRebuildTiming.ON_DEMAND -> {
                    if (needsFullRebuild()) {
                        rebuildFromDisk()
                        return
                    }
                }

                AutoRebuildTiming.SEARCH_OPEN -> Unit
            }
        }
        syncFromDisk()
    }

    /**
     * 进入搜索页前调用：按设置决定是否自动全量重建；否则增量同步并修正过期条目。
     */
    suspend fun prepareForSearch() {
        val settings = preferences.settings.value
        if (settings.autoRebuildEnabled) {
            when (settings.autoRebuildTiming) {
                AutoRebuildTiming.SEARCH_OPEN -> {
                    rebuildFromDisk()
                    return
                }

                AutoRebuildTiming.ON_DEMAND -> {
                    if (needsFullRebuild()) {
                        rebuildFromDisk()
                        return
                    }
                }

                AutoRebuildTiming.APP_START -> Unit
            }
        }
        syncFromDisk()
    }

    /** 扫描磁盘上的全部 Markdown 文件，增量更新数据库并清理已删除的条目。 */
    suspend fun syncFromDisk() = withContext(Dispatchers.IO) {
        repoLock.mutex.withLock {
            val files = diskMarkdownFiles()
            val existing = dao.getAll().associateBy { it.relativePath }
            val currentPaths = mutableSetOf<String>()
            files.forEach { file ->
                val relativePath = file.relativeTo(notesRoot).path
                currentPaths += relativePath
                val title = file.nameWithoutExtension
                val folder = folderOf(file)
                val lastModified = file.lastModified()
                val old = existing[relativePath]
                if (old == null ||
                    old.lastModified != lastModified ||
                    old.title != title ||
                    old.folder != folder
                ) {
                    val content = runCatching { file.readText() }.getOrNull() ?: return@forEach
                    dao.upsert(
                        NoteEntity(
                            relativePath = relativePath,
                            title = title,
                            content = content,
                            folder = folder,
                            lastModified = lastModified
                        )
                    )
                }
            }
            val stalePaths = existing.keys - currentPaths
            if (stalePaths.isNotEmpty()) {
                dao.deleteByPaths(stalePaths.toList())
            }
            val indexedCount = dao.count()
            updateStatus {
                it.copy(
                    indexedCount = indexedCount,
                    diskCount = files.size,
                    isStale = indexedCount != files.size,
                    lastError = null
                )
            }
        }
    }

    /**
     * 手动/自动全量重建索引：先在内存中扫描全部笔记，再在事务中整体替换索引，
     * 保证重建过程中搜索看到的是完整旧索引或完整新索引，不会看到空库/半成品。
     */
    suspend fun rebuildFromDisk(): Result<Int> {
        _status.update { it.copy(isRebuilding = true, lastError = null) }
        return try {
            val count = withContext(Dispatchers.IO) {
                repoLock.mutex.withLock {
                    val entities = diskMarkdownFiles().mapNotNull { file ->
                        val content = runCatching { file.readText() }.getOrNull() ?: return@mapNotNull null
                        NoteEntity(
                            relativePath = file.relativeTo(notesRoot).path,
                            title = file.nameWithoutExtension,
                            content = content,
                            folder = folderOf(file),
                            lastModified = file.lastModified()
                        )
                    }
                    dao.replaceAll(entities)
                    val now = System.currentTimeMillis()
                    preferences.setLastRebuiltAt(now)
                    updateStatus {
                        it.copy(
                            indexedCount = entities.size,
                            diskCount = entities.size,
                            isStale = false,
                            lastRebuiltAt = now,
                            lastError = null
                        )
                    }
                    entities.size
                }
            }
            _status.update { it.copy(isRebuilding = false) }
            Result.success(count)
        } catch (e: Exception) {
            _status.update {
                it.copy(
                    isRebuilding = false,
                    lastError = e.message ?: "重建索引失败"
                )
            }
            Result.failure(e)
        }
    }

    /** 刷新索引统计状态（索引数量、磁盘数量、是否过期）。 */
    suspend fun refreshStatus() {
        withContext(Dispatchers.IO) {
            val indexedCount = runCatching { dao.count() }.getOrDefault(0)
            val diskCount = diskMarkdownFiles().size
            updateStatus {
                it.copy(
                    indexedCount = indexedCount,
                    diskCount = diskCount,
                    isStale = indexedCount != diskCount,
                    lastRebuiltAt = preferences.lastRebuiltAt()
                )
            }
        }
    }

    /** 检测索引条目的路径集合与磁盘是否一致，不一致时需要全量重建。 */
    private suspend fun needsFullRebuild(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val diskPaths = diskMarkdownFiles()
                .map { it.relativeTo(notesRoot).path }
                .toSet()
            val indexedPaths = dao.getAll().map { it.relativePath }.toSet()
            indexedPaths != diskPaths
        }.getOrDefault(true)
    }

    /** 索引单篇笔记（保存/创建后调用），失败不影响文件本身。 */
    suspend fun indexNoteFile(relativePath: String) = withContext(Dispatchers.IO) {
        val file = File(notesRoot, relativePath)
        if (!file.isFile) {
            dao.deleteByPath(relativePath)
            return@withContext
        }
        val content = runCatching { file.readText() }.getOrNull() ?: return@withContext
        dao.upsert(
            NoteEntity(
                relativePath = relativePath,
                title = file.nameWithoutExtension,
                content = content,
                folder = folderOf(file),
                lastModified = file.lastModified()
            )
        )
    }

    /** 保存笔记内容成功后更新索引。 */
    suspend fun upsertContent(relativePath: String, content: String, lastModified: Long) {
        withContext(Dispatchers.IO) {
            val file = File(notesRoot, relativePath)
            dao.upsert(
                NoteEntity(
                    relativePath = relativePath,
                    title = file.nameWithoutExtension,
                    content = content,
                    folder = folderOf(file),
                    lastModified = lastModified
                )
            )
        }
    }

    suspend fun deleteNote(relativePath: String) {
        withContext(Dispatchers.IO) { dao.deleteByPath(relativePath) }
    }

    /** 全部笔记中按标题/正文 LIKE 搜索，返回带命中位置与摘要的结果。 */
    suspend fun search(keyword: String): List<NoteSearchResult> = withContext(Dispatchers.IO) {
        val query = keyword.trim()
        if (query.isEmpty()) return@withContext emptyList()
        val pattern = "%${escapeLike(query)}%"
        val rows = dao.search(pattern)
        rows.mapNotNull { entity ->
            val titleMatches = findKeywordMatches(entity.title, query)
            val contentMatches = findKeywordMatches(entity.content, query)
            if (titleMatches.isEmpty() && contentMatches.isEmpty()) return@mapNotNull null
            val note = Note(
                title = entity.title,
                folder = entity.folder,
                lastModified = entity.lastModified,
                relativePath = entity.relativePath
            )
            val firstMatchLine = contentMatches.firstOrNull()?.let { range ->
                entity.content.take(range.first).count { it == '\n' } + 1
            }
            NoteSearchResult(
                note = note,
                titleMatches = titleMatches,
                contentMatches = contentMatches,
                snippet = buildSearchSnippet(entity.content, query, contentMatches),
                firstMatchLine = firstMatchLine,
                totalMatches = titleMatches.size + contentMatches.size
            )
        }
    }

    private fun updateStatus(transform: (IndexStatus) -> IndexStatus) {
        // 重建过程中保留 isRebuilding 标记，避免同步统计覆盖进度状态
        _status.update { current ->
            val updated = transform(current)
            updated.copy(isRebuilding = current.isRebuilding)
        }
    }

    private fun diskMarkdownFiles(): List<File> = notesRoot.walkTopDown()
        .onEnter { !it.name.startsWith(".") }
        .filter { it.isFile && it.isMarkdown() && !it.name.startsWith(".") }
        .toList()

    private fun folderOf(file: File): String? =
        file.parentFile?.takeIf { it.absolutePath != notesRoot.absolutePath }?.name

    private fun File.isMarkdown(): Boolean = extension.equals("md", ignoreCase = true)

    private fun escapeLike(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '!', '%', '_' -> {
                    append('!')
                    append(ch)
                }

                else -> append(ch)
            }
        }
    }
}
