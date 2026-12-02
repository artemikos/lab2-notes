package edu.androidsec.notes.ui.navigation

import android.widget.Toast
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.padding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import edu.androidsec.notes.R
import edu.androidsec.notes.deeplink.IncomingNote
import edu.androidsec.notes.ui.list.NotesListScreen
import edu.androidsec.notes.ui.note.NoteScreen
import edu.androidsec.notes.ui.search.SearchScreen
import kotlinx.coroutines.flow.StateFlow

@Composable
fun NotesNavHost(
    incoming: StateFlow<IncomingNote>,
    onIncomingConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val incomingValue by incoming.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(incomingValue) {
        when (val value = incomingValue) {
            is IncomingNote.Open -> {
                navController.navigate(NoteRoute(value.id))
                onIncomingConsumed()
            }

            IncomingNote.Invalid -> {
                Toast.makeText(
                    context,
                    R.string.deeplink_invalid,
                    Toast.LENGTH_LONG,
                ).show()

                onIncomingConsumed()
            }

            IncomingNote.None -> Unit
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
    ) { padding ->

        NavHost(
            navController = navController,
            startDestination = ListRoute,
            modifier = Modifier.padding(padding),
        ) {
            composable<ListRoute> {
                NotesListScreen(
                    onOpenNote = { id ->
                        navController.navigate(NoteRoute(id))
                    },
                    onSearch = {
                        navController.navigate(SearchRoute)
                    },
                    snackbarHostState = snackbarHostState,
                )
            }

            composable<SearchRoute> {
                SearchScreen(
                    onOpenNote = { id ->
                        navController.navigate(NoteRoute(id))
                    },
                    onBack = {
                        navController.popBackStack()
                    },
                )
            }

            composable<NoteRoute> { entry ->
                val route = entry.toRoute<NoteRoute>()

                NoteScreen(
                    noteId = route.id,
                    onBack = {
                        navController.popBackStack()
                    },
                    snackbarHostState = snackbarHostState,
                )
            }
        }
    }
}
