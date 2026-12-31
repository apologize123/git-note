package com.git.note

import android.app.Application
import com.git.note.data.NoteIndexRepository
import com.git.note.data.sync.SyncScheduler
import com.git.note.di.appModule
import com.git.note.di.navigationModule
import com.git.note.di.viewModelModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@MainApplication)
            modules(appModule, viewModelModule, navigationModule)
        }
        // 按设置页配置的后台同步策略安排周期任务：未配置远程仓库或等待用户处理冲突时为无操作
        org.koin.core.context.GlobalContext.get().get<SyncScheduler>().apply()
        // 全文索引：按设置决定启动时自动重建或增量同步
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                org.koin.core.context.GlobalContext.get().get<NoteIndexRepository>().onAppStart()
            }
        }
    }
}
