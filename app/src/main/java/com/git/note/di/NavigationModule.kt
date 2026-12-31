package com.git.note.di

import com.git.note.navigation.AppNavigator
import com.git.note.ui.screen.notes.NotesDestination
import com.git.note.ui.screen.notes.NotesRoute
import com.git.note.ui.screen.notes.rememberNotesCoordinator
import com.git.note.ui.screen.settings.SettingsDestination
import com.git.note.ui.screen.settings.SettingsRoute
import com.git.note.ui.screen.settings.rememberSettingsCoordinator
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

/**
 * 导航图：使用 Koin 的 Navigation3 集成（koin-compose-navigation3），
 * 每个页面以 `navigation<Destination> { router -> ... }` 注册，
 * 路由参数 router 通过 parametersOf(router) 传给该页面的 ViewModel，
 * 由 `AppScreen` 中的 `koinEntryProvider()` 汇总提供给 NavDisplay。
 */
@OptIn(KoinExperimentalAPI::class)
val navigationModule = module {

    single { AppNavigator() }

    navigation<NotesDestination> { router ->
        NotesRoute(
            coordinator = rememberNotesCoordinator(
                koinViewModel(parameters = { parametersOf(router) })
            )
        )
    }
    navigation<SettingsDestination> { router ->
        SettingsRoute(
            coordinator = rememberSettingsCoordinator(
                koinViewModel(parameters = { parametersOf(router) })
            )
        )
    }
}
