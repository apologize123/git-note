package com.git.note.di

import com.git.note.data.AppAboutProvider
import com.git.note.data.EditorPreferences
import com.git.note.data.NoteImageStore
import com.git.note.data.NoteRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import java.io.File

/**
 * 应用级依赖：数据源、Repository、UseCase 等在此注册。
 */
val appModule = module {
    single { EditorPreferences(context = androidContext()) }
    single { AppAboutProvider(context = androidContext()) }
    // 笔记与文件夹只保存在 app 内部私有目录 filesDir/notes 下
    single { NoteRepository(rootDir = File(androidContext().filesDir, "notes")) }
    single {
        NoteImageStore(
            rootDir = File(androidContext().filesDir, "notes"),
            contentResolver = androidContext().contentResolver
        )
    }
}
