package com.git.note.di

import com.git.note.data.NoteRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import java.io.File

/**
 * 应用级依赖：数据源、Repository、UseCase 等在此注册。
 */
val appModule = module {
    // 笔记与文件夹全部保存在 app 私有目录 filesDir/notes 下
    single { NoteRepository(rootDir = File(androidContext().filesDir, "notes")) }
}
