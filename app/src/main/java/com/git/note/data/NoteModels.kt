package com.git.note.data

/**
 * 笔记文件夹（对应 notes 目录下的一个子目录）。
 */
data class NoteFolder(
    val name: String,
    /** 文件夹内直接包含的 Markdown 笔记数量（用于抽屉展示） */
    val noteCount: Int = 0
)

/**
 * 一篇 Markdown 笔记（对应 notes 目录下的一个 .md 文件）。
 *
 * @param title 文件名（不含 .md 后缀）
 * @param folder 所在文件夹名；为 null 表示直接位于 notes 根目录
 * @param lastModified 最后修改时间（毫秒时间戳）
 * @param relativePath 相对 notes 根目录的路径，用作列表项的唯一 key
 * @param preview 列表展示用的正文纯文本摘要（已去除常见 Markdown 标记）
 */
data class Note(
    val title: String,
    val folder: String?,
    val lastModified: Long,
    val relativePath: String,
    val preview: String = ""
)
