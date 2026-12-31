package com.git.note

import android.app.Application
import com.git.note.di.appModule
import com.git.note.di.navigationModule
import com.git.note.di.viewModelModule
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
    }
}
