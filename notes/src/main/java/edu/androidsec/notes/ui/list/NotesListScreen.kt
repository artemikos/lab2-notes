
package edu.androidsec.notes.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.androidsec.notes.R
import edu.androidsec.notes.appContainer
import edu.androidsec.notes.domain.Note
import edu.androidsec.notes.ui.navigation.NoteRoute
import kotlinx.coroutines.launch

@Composable
fun NotesListScreen(
    onOpenNote: (Long) -> Unit,
    onSearch: () -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    val container = LocalContext.current.appContainer

    val viewModel: NotesListViewModel = viewModel {
        NotesListViewModel(container.notesRepository)
    }

    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val pendingIds by container.pendingDeletionManager.pendingIds.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()

    fun deleteNote(id: Long) {
        scope.launch {
            val completion = container.pendingDeletionManager.scheduleDelete(id)

            val snackbarJob = launch {
                val result = snackbarHostState.showSnackbar(
                    message = "Заметка удалена",
                    actionLabel = "Отменить",
                    withDismissAction = true,
                    duration = SnackbarDuration.Indefinite,
                )

                if (result == SnackbarResult.ActionPerformed) {
                    container.pendingDeletionManager.undoDelete(id)
                }
            }

            val deleted = completion.await()

            if (deleted) {
                snackbarHostState.currentSnackbarData?.dismiss()
            }

            snackbarJob.join()
        }
    }

    NotesListContent(
        notes = notes?.filterNot { it.id in pendingIds },
        onOpen = onOpenNote,
        onAdd = {
            onOpenNote(NoteRoute.NEW_NOTE_ID)
        },
        onDelete = ::deleteNote,
        onSearch = onSearch,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotesListContent(
    notes: List<Note>?,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onDelete: (Long) -> Unit,
    onSearch: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.list_title))
                },
                actions = {
                    IconButton(onClick = onSearch) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = stringResource(R.string.search_open),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(R.string.list_add),
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                notes == null -> {
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center),
                    )
                }

                notes.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.list_empty),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                    ) }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            horizontal = 16.dp,
                            vertical = 8.dp,
                        ),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(notes, key = { it.id }) { note ->
                            NoteRow(
                                note = note,
                                onClick = {
                                    onOpen(note.id)
                                },
                                onDelete = {
                                    onDelete(note.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteRow(
    note: Note,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = 16.dp,
                end = 4.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        ) {
            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = note.title.ifBlank {
                        "Без названия"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (!note.isSecret && note.body.isNotBlank()) {
                    Text(
                        text = note.body,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (note.isSecret) {
                Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.note_secret_label))
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.list_delete),
                )
            }
        }
    }
}
