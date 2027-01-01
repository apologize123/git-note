package com.git.note.di

import com.git.note.data.AppAboutProvider
import com.git.note.data.EditorPreferences
import com.git.note.data.NoteImageStore
import com.git.note.data.NoteIndexRepository
import com.git.note.data.NotePinPreferences
import com.git.note.data.NoteRepository
import com.git.note.data.SearchIndexPreferences
import com.git.note.data.git.GitManager
import com.git.note.data.git.GitPreferences
import com.git.note.data.git.GitSyncManager
import com.git.note.data.git.NoteChangeNotifier
import com.git.note.data.git.RepoLock
import com.git.note.data.local.NoteDatabase
import com.git.note.data.sync.SyncSchedulePreferences
import com.git.note.data.sync.SyncScheduler
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import kotlinx.coroutines.Dispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import java.io.File

/**
 * 应用级依赖：数据源、Repository、UseCase 等在此注册。
 */
val appModule = module {
    single { EditorPreferences(context = androidContext()) }
    single { NotePinPreferences(context = androidContext()) }
    single { AppAboutProvider(context = androidContext()) }
    single { RepoLock() }
    single { NoteChangeNotifier() }
    // 笔记与文件夹只保存在 app 内部私有目录 filesDir/notes 下；.git 也位于该目录
    single { File(androidContext().filesDir, "notes") }
    single {
        Room.databaseBuilder<NoteDatabase>(androidContext(), NoteDatabase.NAME)
            .setDriver(AndroidSQLiteDriver())
            .build()
    }
    single { get<NoteDatabase>().noteDao() }
    single { SearchIndexPreferences(context = androidContext()) }
    single {
        NoteIndexRepository(
            rootDir = get(),
            dao = get(),
            repoLock = get(),
            preferences = get()
        )
    }
    single {
        NoteRepository(
            rootDir = get(),
            repoLock = get(),
            noteIndexRepository = get(),
            editorPreferences = get(),
            notePinPreferences = get()
        )
    }
    single {
        NoteImageStore(
            rootDir = get(),
            contentResolver = androidContext().contentResolver,
            editorPreferences = get(),
            repoLock = get(),
        )
    }

    // ---- Git 同步 ----
    single { GitManager(rootDir = get<File>()) }
    single { GitPreferences(context = androidContext()) }
    single {
        GitSyncManager(
            git = get(),
            credentials = get(),
            repoLock = get(),
            noteChangeNotifier = get(),
            io = Dispatchers.IO
        )
    }

    // ---- 后台定时同步 ----
    single { SyncSchedulePreferences(context = androidContext()) }
    single { SyncScheduler(context = androidContext(), preferences = get()) }
}
