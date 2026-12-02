package edu.androidsec.notes.ui.note

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.androidsec.notes.R
import edu.androidsec.notes.appContainer
import edu.androidsec.notes.photo.PhotoStore
import edu.androidsec.notes.photo.rememberPhotoPicker
import edu.androidsec.notes.reminder.rememberNotificationPermission
import edu.androidsec.notes.share.ShareNote
import edu.androidsec.notes.domain.NoteInputValidator
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import kotlinx.coroutines.flow.collect
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager

import androidx.compose.material3.Switch
import androidx.compose.runtime.DisposableEffect

@Composable
fun NoteScreen(
    noteId: Long,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    val context = LocalContext.current
    val container = context.appContainer
    val scope = rememberCoroutineScope()
    val deletionManager = container.pendingDeletionManager

    val viewModel: NoteViewModel = viewModel(key = "note-$noteId") {
        NoteViewModel(
            noteId,
            container.notesRepository,
            container.photoStore,
            container.reminderScheduler
        )
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val window = context.findActivity()?.window
    DisposableEffect(window, state.isSecret) {
        if (state.isSecret) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    val requestNotificationPermission =
        rememberNotificationPermission(onGranted = viewModel::scheduleReminder)

    val pickPhoto = rememberPhotoPicker(onPicked = viewModel::onPhotoPicked)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is NoteEvent.Message ->
                    Toast.makeText(context, event.resId, Toast.LENGTH_SHORT).show()

                NoteEvent.Close -> onBack()
            }
        }
    }

    NoteContent(
        state = state,
        photoStore = container.photoStore,
        onBack = onBack,
        onDelete = {
            if (state.isNew) {
                onBack()
            } else {
                scope.launch {
                    val completion = deletionManager.scheduleDelete(noteId)

                    val snackbarJob = launch {
                        val result = snackbarHostState.showSnackbar(
                            message = "Заметка удалена",
                            actionLabel = "Отменить",
                            withDismissAction = true,
                            duration = SnackbarDuration.Indefinite
                        )

                        if (result == SnackbarResult.ActionPerformed) {
                            deletionManager.undoDelete(noteId)
                        }
                    }

                    val deleted = completion.await()

                    if (deleted) {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        onBack()
                    }

                    snackbarJob.join()
                }
            }
        },
        onTitleChange = viewModel::onTitleChange,
        onBodyChange = viewModel::onBodyChange,
        onTagsChange = viewModel::onTagsChange,
        onSecretChange = viewModel::onSecretChange,
        onCopyText = { copyNoteText(context, state.title, state.body) },
        onAttachPhoto = pickPhoto,
        onRemovePhoto = viewModel::removePhoto,
        onSave = viewModel::save,
        onRemind = requestNotificationPermission,
        onShare = {
            ShareNote.shareNoteAsFile(context, state.toNote())
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteContent(
    state: NoteUiState,
    photoStore: PhotoStore,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onSecretChange: (Boolean) -> Unit,
    onCopyText: () -> Unit,
    onAttachPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSave: () -> Unit,
    onRemind: () -> Unit,
    onShare: () -> Unit,
) {
    val titleState = rememberTextFieldState()
    val bodyState = rememberTextFieldState()
    val tagsState = rememberTextFieldState()
    var titleError by remember { mutableStateOf<NoteInputValidator.Error?>(null) }
    var bodyError by remember { mutableStateOf<NoteInputValidator.Error?>(null) }
    var tagsError by remember { mutableStateOf<NoteInputValidator.Error?>(null) }

    LaunchedEffect(state.title) {
        if (titleState.text.toString() != state.title) {
            titleState.edit { replace(0, length, state.title) }
        }
    }
    LaunchedEffect(state.body) {
        if (bodyState.text.toString() != state.body) {
            bodyState.edit { replace(0, length, state.body) }
        }
    }
    LaunchedEffect(state.tags) {
        if (tagsState.text.toString() != state.tags) {
            tagsState.edit { replace(0, length, state.tags) }
        }
    }

    LaunchedEffect(titleState) {
        snapshotFlow { titleState.text.toString() }.collect(onTitleChange)
    }
    LaunchedEffect(bodyState) {
        snapshotFlow { bodyState.text.toString() }.collect(onBodyChange)
    }
    LaunchedEffect(tagsState) {
        snapshotFlow { tagsState.text.toString() }.collect(onTagsChange)
    }

    val titleTransformation = remember {
        InputTransformation {
            val candidate = asCharSequence().toString()
            val error = NoteInputValidator.validateTitle(candidate)
            if (error != null) {
                revertAllChanges()
                titleError = error
            } else {
                titleError = null
            }
        }
    }
    val bodyTransformation = remember {
        InputTransformation {
            val error = NoteInputValidator.validateBody(asCharSequence().toString())
            if (error != null) {
                revertAllChanges()
                bodyError = error
            } else {
                bodyError = null
            }
        }
    }
    val tagsTransformation = remember {
        InputTransformation {
            if (!NoteInputValidator.isTagsInputAllowed(asCharSequence().toString())) {
                revertAllChanges()
                tagsError = NoteInputValidator.Error.TAGS_INVALID
            } else {
                tagsError = null
            }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isNew) R.string.note_title_new else R.string.note_title_edit))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.note_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.note_delete))
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.isNotFound -> Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.note_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        state = titleState,
                        inputTransformation = titleTransformation,
                        label = { Text(stringResource(R.string.note_field_title)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        isError = titleError != null,
                        supportingText = {
                            Text(
                                titleError?.let { validationMessage(it) } ?: stringResource(R.string.note_title_hint),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        state = bodyState,
                        inputTransformation = bodyTransformation,
                        label = { Text(stringResource(R.string.note_field_body)) },
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4),
                        isError = bodyError != null,
                        supportingText = {
                            Text(
                                bodyError?.let { validationMessage(it) } ?: stringResource(R.string.note_body_hint),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        state = tagsState,
                        inputTransformation = tagsTransformation,
                        label = { Text(stringResource(R.string.note_field_tags)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        isError = tagsError != null,
                        supportingText = {
                            Text(
                                tagsError?.let { validationMessage(it) } ?: stringResource(R.string.note_tags_hint),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.note_secret_label), modifier = Modifier.weight(1f))
                        Switch(checked = state.isSecret, onCheckedChange = onSecretChange)
                    }

                    state.photoPath?.let { NotePhoto(path = it, photoStore = photoStore) }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onAttachPhoto) { Text(stringResource(R.string.note_attach_photo)) }
                        if (state.photoPath != null) {
                            OutlinedButton(onClick = onRemovePhoto) { Text(stringResource(R.string.note_remove_photo)) }
                        }
                    }

                    Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.note_save))
                    }
                    OutlinedButton(
                        onClick = onCopyText,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("⧉")
                        Text(stringResource(R.string.note_copy_text))
                    }
                    OutlinedButton(onClick = onRemind, enabled = !state.isNew, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.note_remind))
                    }
                    OutlinedButton(onClick = onShare, enabled = !state.isNew && !state.isSecret, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.note_share))
                    }
                    if (state.isNew) {
                        Text(stringResource(R.string.note_save_first), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun validationMessage(error: NoteInputValidator.Error): String = when (error) {
    NoteInputValidator.Error.TITLE_TOO_LONG -> stringResource(R.string.note_error_title_length)
    NoteInputValidator.Error.TITLE_MULTILINE -> stringResource(R.string.note_error_title_lines)
    NoteInputValidator.Error.BODY_TOO_LONG -> stringResource(R.string.note_error_body_length)
    NoteInputValidator.Error.TAGS_INVALID -> stringResource(R.string.note_error_tags)
}

@Composable
private fun NotePhoto(path: String, photoStore: PhotoStore) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = path) {
        value = photoStore.loadPreview(path)
    }
    bitmap?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = stringResource(R.string.note_photo_description),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun copyNoteText(context: Context, title: String, body: String) {
    val text = listOf(title, body).filter { it.isNotBlank() }.joinToString("\n")
    val clip = ClipData.newPlainText(context.getString(R.string.note_copy_label), text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    Toast.makeText(context, R.string.note_copied, Toast.LENGTH_SHORT).show()
}
