package com.git.note.di

import com.git.note.ui.screen.app.AppViewModel
import com.git.note.ui.screen.notes.NotesViewModel
import com.git.note.ui.screen.settings.SettingsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * 各页面的 ViewModel 在此注册。
 */
val viewModelModule = module {
    viewModelOf(::AppViewModel)
    viewModelOf(::NotesViewModel)
    viewModelOf(::SettingsViewModel)
}
