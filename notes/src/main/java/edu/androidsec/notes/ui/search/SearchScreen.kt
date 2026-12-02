package edu.androidsec.notes.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.androidsec.notes.R
import edu.androidsec.notes.appContainer
import edu.androidsec.notes.data.NoteSort
import edu.androidsec.notes.domain.Note
import androidx.compose.material.icons.filled.Lock

@Composable
fun SearchScreen(onOpenNote: (Long) -> Unit, onBack: () -> Unit) {
    val repository = LocalContext.current.appContainer.notesRepository
    val viewModel: SearchViewModel = viewModel { SearchViewModel(repository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()

    SearchContent(
        state = state,
        results = results,
        onQueryChange = viewModel::setQuery,
        onSortChange = viewModel::setSort,
        onOpenNote = onOpenNote,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchContent(
    state: SearchUiState,
    results: List<Note>?,
    onQueryChange: (String) -> Unit,
    onSortChange: (NoteSort) -> Unit,
    onOpenNote: (Long) -> Unit,
    onBack: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.search_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.note_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.search_query)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.search_sort_label), modifier = Modifier.weight(1f))
                androidx.compose.material3.TextButton(onClick = { menuExpanded = true }) {
                    Text(sortLabel(state.sort))
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.search_sort_title)) },
                        onClick = { onSortChange(NoteSort.TITLE); menuExpanded = false },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.search_sort_newest)) },
                        onClick = { onSortChange(NoteSort.UPDATED_NEWEST); menuExpanded = false },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.search_sort_oldest)) },
                        onClick = { onSortChange(NoteSort.UPDATED_OLDEST); menuExpanded = false },
                    )
                }
            }
            when {
                results == null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                results.isEmpty() -> Text(stringResource(R.string.search_empty), style = MaterialTheme.typography.bodyMedium)
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(results, key = { it.id }) { note ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenNote(note.id) },
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    note.title.ifBlank { stringResource(R.string.note_untitled) },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (note.isSecret) {
                                    Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.note_secret_label))
                                }
                                if (!note.isSecret && note.body.isNotBlank()) {
                                    Text(note.body, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun sortLabel(sort: NoteSort): String = when (sort) {
    NoteSort.TITLE -> stringResource(R.string.search_sort_title)
    NoteSort.UPDATED_NEWEST -> stringResource(R.string.search_sort_newest)
    NoteSort.UPDATED_OLDEST -> stringResource(R.string.search_sort_oldest)
}
