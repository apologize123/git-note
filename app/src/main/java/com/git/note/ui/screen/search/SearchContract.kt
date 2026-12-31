package com.git.note.ui.screen.search

import androidx.navigation3.runtime.NavKey
import com.git.note.data.NoteSearchResult
import kotlinx.serialization.Serializable

@Serializable
data object SearchDestination : NavKey

data class SearchState(
    val query: String = "",
    val results: List<NoteSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false
)

data class SearchActions(
    val onBack: () -> Unit = {},
    val onQueryChange: (String) -> Unit = {},
    /** 打开搜索结果：跳转到编辑器并高亮/定位关键字 */
    val onOpenResult: (relativePath: String, keyword: String) -> Unit = { _, _ -> }
)
