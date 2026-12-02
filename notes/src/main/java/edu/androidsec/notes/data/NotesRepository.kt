package edu.androidsec.notes.data

import edu.androidsec.notes.data.db.NoteDao
import edu.androidsec.notes.data.db.toDomain
import edu.androidsec.notes.data.db.toEntity
import edu.androidsec.notes.domain.Note
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import edu.androidsec.notes.domain.NoteInputValidator

class NoteValidationException(
    val errors: List<NoteInputValidator.Error>,
) : IllegalArgumentException("Invalid note input: ${errors.joinToString()}")

enum class NoteSort {
    TITLE,
    UPDATED_NEWEST,
    UPDATED_OLDEST,
}

/** Порт доступа к заметкам. ViewModel-и зависят только от него. */
interface NotesRepository {
    fun observeAll(): Flow<List<Note>>
    fun search(query: String, sort: NoteSort): Flow<List<Note>>
    suspend fun get(id: Long): Note?
    /** Сохраняет заметку и возвращает её id (для новой заметки — только что выданный). */
    suspend fun save(note: Note): Long
    suspend fun delete(id: Long)
}

class RoomNotesRepository(private val dao: NoteDao) : NotesRepository {

    override fun observeAll(): Flow<List<Note>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }
    override fun search(query: String, sort: NoteSort): Flow<List<Note>> {
        val pattern = escapeLikePattern(query)
        val result = when (sort) {
            NoteSort.TITLE -> dao.searchByTitle(pattern)
            NoteSort.UPDATED_NEWEST -> dao.searchNewest(pattern)
            NoteSort.UPDATED_OLDEST -> dao.searchOldest(pattern)
        }
        return result.map { notes -> notes.map { it.toDomain() } }
    }
    override suspend fun get(id: Long): Note? = dao.getById(id)?.toDomain()

    override suspend fun save(note: Note): Long {
        val errors = NoteInputValidator.validate(note.title, note.body, note.tags)
        if (errors.isNotEmpty()) throw NoteValidationException(errors)

        val stamped = note.copy(updatedAt = System.currentTimeMillis())
        val rowId = dao.upsert(stamped.toEntity())
        return if (note.isNew) rowId else note.id
    }

    override suspend fun delete(id: Long) = dao.deleteById(id)
    private fun escapeLikePattern(value: String): String =
        value.replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
}
