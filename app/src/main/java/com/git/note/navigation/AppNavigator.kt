package com.git.note.navigation

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.git.note.ui.screen.notes.NotesDestination

/**
 * 应用导航器：持有 Navigation3 的返回栈，提供页面跳转与返回。
 * 作为 Koin 单例注册，供 Koin 的 navigation<T> 导航条目注入使用。
 */
@Stable
class AppNavigator {

    val backStack: NavBackStack<NavKey> = NavBackStack(NotesDestination)

    /**
     * 入栈目标页面；若目标已在栈顶则忽略，避免连续点击产生重复页面。
     */
    fun navigateTo(destination: NavKey) {
        if (backStack.lastOrNull() != destination) {
            backStack.add(destination)
        }
    }

    /**
     * 返回上一页；已在起始页时不做处理。
     */
    fun navigateBack() {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }
}
