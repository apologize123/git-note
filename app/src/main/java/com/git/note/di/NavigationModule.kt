package com.git.note.di

import com.git.note.navigation.AppNavigator
import com.git.note.ui.screen.behavior.BehaviorSettingsDestination
import com.git.note.ui.screen.behavior.BehaviorSettingsRoute
import com.git.note.ui.screen.behavior.rememberBehaviorSettingsCoordinator
import com.git.note.ui.screen.editor.EditorDestination
import com.git.note.ui.screen.editor.EditorRoute
import com.git.note.ui.screen.editor.rememberEditorCoordinator
import com.git.note.ui.screen.font.FontSettingsDestination
import com.git.note.ui.screen.font.FontSettingsRoute
import com.git.note.ui.screen.font.rememberFontSettingsCoordinator
import com.git.note.ui.screen.git.GitConflictDestination
import com.git.note.ui.screen.git.GitConflictRoute
import com.git.note.ui.screen.git.GitSettingsDestination
import com.git.note.ui.screen.git.GitSettingsRoute
import com.git.note.ui.screen.git.rememberGitConflictCoordinator
import com.git.note.ui.screen.git.rememberGitSettingsCoordinator
import com.git.note.ui.screen.index.IndexSettingsDestination
import com.git.note.ui.screen.index.IndexSettingsRoute
import com.git.note.ui.screen.index.rememberIndexSettingsCoordinator
import com.git.note.ui.screen.notes.NotesDestination
import com.git.note.ui.screen.notes.NotesRoute
import com.git.note.ui.screen.notes.rememberNotesCoordinator
import com.git.note.ui.screen.search.SearchDestination
import com.git.note.ui.screen.search.SearchRoute
import com.git.note.ui.screen.search.rememberSearchCoordinator
import com.git.note.ui.screen.settings.SettingsDestination
import com.git.note.ui.screen.settings.SettingsRoute
import com.git.note.ui.screen.settings.rememberSettingsCoordinator
import com.git.note.ui.screen.toolbar.ToolbarSettingsDestination
import com.git.note.ui.screen.toolbar.ToolbarSettingsRoute
import com.git.note.ui.screen.toolbar.rememberToolbarSettingsCoordinator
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
    navigation<SearchDestination> { router ->
        SearchRoute(
            coordinator = rememberSearchCoordinator(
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
    navigation<EditorDestination> { router ->
        EditorRoute(
            coordinator = rememberEditorCoordinator(
                koinViewModel(parameters = { parametersOf(router) })
            )
        )
    }
    navigation<ToolbarSettingsDestination> { router ->
        ToolbarSettingsRoute(
            coordinator = rememberToolbarSettingsCoordinator(
                koinViewModel(parameters = { parametersOf(router) })
            )
        )
    }
    navigation<FontSettingsDestination> { router ->
        FontSettingsRoute(
            coordinator = rememberFontSettingsCoordinator(
                koinViewModel(parameters = { parametersOf(router) })
            )
        )
    }
    navigation<BehaviorSettingsDestination> { router ->
        BehaviorSettingsRoute(
            coordinator = rememberBehaviorSettingsCoordinator(
                koinViewModel(parameters = { parametersOf(router) })
            )
        )
    }
    navigation<IndexSettingsDestination> { router ->
        IndexSettingsRoute(
            coordinator = rememberIndexSettingsCoordinator(
                koinViewModel(parameters = { parametersOf(router) })
            )
        )
    }
    navigation<GitSettingsDestination> { router ->
        GitSettingsRoute(
            coordinator = rememberGitSettingsCoordinator(
                koinViewModel(parameters = { parametersOf(router) })
            )
        )
    }
    navigation<GitConflictDestination> { router ->
        GitConflictRoute(
            coordinator = rememberGitConflictCoordinator(
                koinViewModel(parameters = { parametersOf(router) })
            )
        )
    }
}
