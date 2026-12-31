package com.git.note.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction

@Dao
interface NoteDao {

    @Query("SELECT COUNT(*) FROM notes_index")
    suspend fun count(): Int

    @Query("SELECT * FROM notes_index")
    suspend fun getAll(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<NoteEntity>)

    @Query("DELETE FROM notes_index WHERE relativePath = :relativePath")
    suspend fun deleteByPath(relativePath: String)

    @Query("DELETE FROM notes_index WHERE relativePath IN (:paths)")
    suspend fun deleteByPaths(paths: List<String>)

    @Query("DELETE FROM notes_index")
    suspend fun clear()

    /** 事务内整体替换索引，保证重建期间搜索不会看到半成品数据。 */
    @Transaction
    suspend fun replaceAll(entities: List<NoteEntity>) {
        clear()
        upsertAll(entities)
    }

    /**
     * LIKE 模糊查询标题与正文（本地笔记量小，直接 LIKE 足够）；
     * 标题命中优先，其次按最后修改时间倒序。
     */
    @Query(
        """
        SELECT * FROM notes_index
        WHERE title LIKE :pattern ESCAPE '!'
           OR content LIKE :pattern ESCAPE '!'
        ORDER BY CASE WHEN title LIKE :pattern ESCAPE '!' THEN 0 ELSE 1 END,
                 lastModified DESC
        """
    )
    suspend fun search(pattern: String): List<NoteEntity>
}
