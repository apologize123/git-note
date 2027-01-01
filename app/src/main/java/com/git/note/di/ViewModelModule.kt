package com.git.note.di

import com.git.note.ui.screen.app.AppViewModel
import com.git.note.ui.screen.editor.EditorViewModel
import com.git.note.ui.screen.font.FontSettingsViewModel
import com.git.note.ui.screen.git.config.GitConfigViewModel
import com.git.note.ui.screen.git.conflict.GitConflictViewModel
import com.git.note.ui.screen.git.settings.GitSettingsViewModel
import com.git.note.ui.screen.index.IndexSettingsViewModel
import com.git.note.ui.screen.notes.NotesViewModel
import com.git.note.ui.screen.search.SearchViewModel
import com.git.note.ui.screen.settings.SettingsViewModel
import com.git.note.ui.screen.toolbar.ToolbarSettingsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * 各页面的 ViewModel 在此注册。
 */
val viewModelModule = module {
    viewModelOf(::AppViewModel)
    viewModelOf(::NotesViewModel)
    viewModelOf(::SearchViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::EditorViewModel)
    viewModelOf(::ToolbarSettingsViewModel)
    viewModelOf(::FontSettingsViewModel)
    viewModelOf(::IndexSettingsViewModel)
    viewModelOf(::GitSettingsViewModel)
    viewModelOf(::GitConfigViewModel)
    viewModelOf(::GitConflictViewModel)
}
