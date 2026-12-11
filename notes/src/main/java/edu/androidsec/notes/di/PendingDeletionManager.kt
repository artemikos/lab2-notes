package edu.androidsec.notes.di

import android.content.Context
import edu.androidsec.notes.data.NotesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PendingDeletionManager(
    context: Context,
    private val repository: NotesRepository,
    private val appScope: CoroutineScope,
) {
    companion object {
        private const val PREFS_NAME = "pending_note_deletions"
        private const val DELETE_DELAY = 5_000L
    }

    private val prefs = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    private val _pendingIds = MutableStateFlow(readPendingIds())
    val pendingIds: StateFlow<Set<Long>> = _pendingIds.asStateFlow()

        private val jobs = mutableMapOf<Long, Job>()
    private val completions = mutableMapOf<Long, CompletableDeferred<Boolean>>()

    /**
     * Запланировать удаление.
     * true в результате означает, что заметка удалена;
     * false — что пользователь отменил удаление.
     */
    fun scheduleDelete(id: Long): Deferred<Boolean> {
        undoDelete(id)

        prefs.edit()
            .putBoolean(id.toString(), true)
            .apply()

        updatePendingIds()

        val completion = CompletableDeferred<Boolean>()
        completions[id] = completion

        jobs[id] = appScope.launch {
            delay(DELETE_DELAY)

            repository.delete(id)
            clearPending(id)

            completion.complete(true)
            jobs.remove(id)
            completions.remove(id)
        }

        return completion
    }

    fun undoDelete(id: Long) {
        jobs.remove(id)?.cancel()

        prefs.edit()
            .remove(id.toString())
            .apply()

        updatePendingIds()

        completions.remove(id)?.complete(false)
    }

    /**
     * Вызывается при старте приложения.
     * Все незавершённые удаления завершаются сразу.
     */
    fun restorePendingDeletions() {
        appScope.launch {
            val ids = readPendingIds()

            ids.forEach { id ->
                repository.delete(id)
            }

            prefs.edit().clear().apply()
            updatePendingIds()
        }
    }

    private fun clearPending(id: Long) {
        prefs.edit()
            .remove(id.toString())
            .apply()

        updatePendingIds()
    }

    private fun readPendingIds(): Set<Long> {
        return prefs.all.keys.mapNotNull { it.toLongOrNull() }.toSet()
    }

    private fun updatePendingIds() {
        _pendingIds.value = readPendingIds()
    }
}
