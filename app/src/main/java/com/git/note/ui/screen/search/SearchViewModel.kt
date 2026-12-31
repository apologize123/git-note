package com.git.note.ui.screen.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.git.note.data.NoteIndexRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SearchViewModel(
    savedStateHandle: SavedStateHandle,
    val router: SearchDestination,
    private val noteIndexRepository: NoteIndexRepository
) : ViewModel() {

    private val _stateFlow: MutableStateFlow<SearchState> = MutableStateFlow(SearchState())

    val stateFlow: StateFlow<SearchState> = _stateFlow.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            // 按「全文索引」设置决定是否自动重建，否则增量同步（覆盖 Git 同步、重命名等外部变更）
            noteIndexRepository.prepareForSearch()
            val query = _stateFlow.value.query.trim()
            if (query.isNotEmpty()) performSearch(query)
        }
    }

    fun onQueryChange(query: String) {
        _stateFlow.update { it.copy(query = query) }
        searchJob?.cancel()
        val keyword = query.trim()
        if (keyword.isEmpty()) {
            _stateFlow.update {
                it.copy(results = emptyList(), isSearching = false, hasSearched = false)
            }
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            performSearch(keyword)
        }
    }

    private suspend fun performSearch(keyword: String) {
        _stateFlow.update { it.copy(isSearching = true) }
        val results = noteIndexRepository.search(keyword)
        _stateFlow.update { state ->
            if (state.query.trim() != keyword) {
                state
            } else {
                state.copy(
                    results = results,
                    isSearching = false,
                    hasSearched = true
                )
            }
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 250L
    }
}
