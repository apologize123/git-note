package com.git.note.data.local

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** 笔记搜索索引：保存标题与正文，供搜索及高亮使用（文件仍是最终数据源，可重建）。 */
@Entity(tableName = "notes_index")
data class NoteEntity(
    @PrimaryKey val relativePath: String,
    val title: String,
    val content: String,
    val folder: String?,
    val lastModified: Long
)
