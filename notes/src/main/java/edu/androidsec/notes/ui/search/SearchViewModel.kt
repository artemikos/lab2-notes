package edu.androidsec.notes.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.androidsec.notes.data.NoteSort
import edu.androidsec.notes.data.NotesRepository
import edu.androidsec.notes.domain.Note
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class SearchUiState(
    val query: String = "",
    val sort: NoteSort = NoteSort.UPDATED_NEWEST,
)

class SearchViewModel(repository: NotesRepository) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state

    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<Note>?> = _state
        .flatMapLatest { state -> repository.search(state.query, state.sort) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setQuery(value: String) = _state.update { it.copy(query = value) }
    fun setSort(value: NoteSort) = _state.update { it.copy(sort = value) }
}
