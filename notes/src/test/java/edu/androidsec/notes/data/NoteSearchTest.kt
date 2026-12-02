
package edu.androidsec.notes.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import edu.androidsec.notes.data.db.NoteDao
import edu.androidsec.notes.data.db.NoteEntity
import edu.androidsec.notes.data.db.NotesDatabase
import edu.androidsec.notes.domain.Note
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteSearchTest {

    private val context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private lateinit var db: NotesDatabase
    private lateinit var dao: NoteDao
    private lateinit var repo: RoomNotesRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            context,
            NotesDatabase::class.java
        ).build()

        dao = db.noteDao()
        repo = RoomNotesRepository(dao)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun add(
        title: String,
        body: String = "",
        updatedAt: Long = 1L,
        secret: Boolean = false,
        tags: String = ""
    ): Long = dao.upsert(
        NoteEntity(
            title = title,
            body = body,
            photoPath = null,
            updatedAt = updatedAt,
            tags = tags,
            isSecret = secret,
        )
    )

    private suspend fun found(
        query: String,
        sort: NoteSort = NoteSort.TITLE
    ): List<String> =
        repo.search(query, sort).first().map { it.title }

    @Test
    fun emptyQuery_returnsAllLiveNotes() = runBlocking {
        add("one")
        add("two")

        assertEquals(
            listOf("one", "two"),
            found("")
        )
    }

    @Test
    fun searchesInTitleAndBody() = runBlocking {
        add("Молоко", body = "в магазин")
        add("Работа", body = "купить хлеб")
        add("Другое", body = "ничего")

        assertEquals(listOf("Молоко"), found("Молоко"))
        assertEquals(listOf("Работа"), found("купить"))
        assertEquals(listOf("Молоко"), found("магазин"))
    }

    @Test
    fun percent_isLiteral() = runBlocking {
        add("скидка 50% сегодня")
        add("скидка 50 рублей")

        assertEquals(
            listOf("скидка 50% сегодня"),
            found("%")
        )
        assertEquals(
            listOf("скидка 50% сегодня"),
            found("50%")
        )
    }

    @Test
    fun underscore_isLiteral() = runBlocking {
        add("a_b")
        add("axb")

        assertEquals(listOf("a_b"), found("_"))
        assertEquals(listOf("a_b"), found("a_b"))
    }

    @Test
    fun backslash_isLiteral() = runBlocking {
        add("путь\\к файлу")
        add("путь к файлу")

        assertEquals(
            listOf("путь\\к файлу"),
            found("\\")
        )
    }

    @Test
    fun backslashFollowedByPercent_isLiteral() = runBlocking {
        add("a\\%b")
        add("a%b")
        add("a\\b")

        assertEquals(listOf("a\\%b"), found("\\%"))
    }


    @Test
    fun sqlLikeInput_isTreatedAsPlainText() = runBlocking {
        add("обычная заметка")

        assertTrue(found("' OR 1=1 --").isEmpty())
        assertTrue(found("x%'; DROP TABLE notes; --").isEmpty())

        assertEquals(
            listOf("обычная заметка"),
            found("")
        )
    }


    @Test
    fun sortByTitle() = runBlocking {
        add("banana")
        add("Apple")
        add("cherry")

        assertEquals(
            listOf("Apple", "banana", "cherry"),
            found("", NoteSort.TITLE)
        )
    }

    @Test
    fun sortByDate_newestFirst() = runBlocking {
        add("old", updatedAt = 100)
        add("new", updatedAt = 300)
        add("mid", updatedAt = 200)

        assertEquals(
            listOf("new", "mid", "old"),
            found("", NoteSort.UPDATED_NEWEST)
        )
    }

    @Test
    fun sortByDate_oldestFirst() = runBlocking {
        add("old", updatedAt = 100)
        add("new", updatedAt = 300)
        add("mid", updatedAt = 200)

        assertEquals(
            listOf("old", "mid", "new"),
            found("", NoteSort.UPDATED_OLDEST)
        )
    }





    @Test
    fun secretNote_isSavedWithSecretFlag() = runBlocking {
        val id = repo.save(
            Note(
                title = "Секретная заметка",
                body = "secret text",
                isSecret = true
            )
        )

        val saved = repo.get(id)

        assertNotNull(saved)
        assertTrue(saved!!.isSecret)
    }


    @Test
    fun save_rejectsInvalidNotes() = runBlocking {
        val invalidNotes = listOf(
            Note(title = "a".repeat(101)),
            Note(title = "строка 1\nстрока 2"),
            Note(title = "ok", body = "b".repeat(5001)),
            Note(title = "ok", tags = "a b c d e f"),
            Note(title = "ok", tags = "BadTag"),
            Note(title = "ok", tags = "a".repeat(21)),
            Note(title = "ok", tags = "a  b")
        )

        for (note in invalidNotes) {
            try {
                repo.save(note)
                fail("Ожидалась ошибка валидации: $note")
            } catch (expected: NoteValidationException) {
                assertFalse(expected.errors.isEmpty())
            }
        }

        assertTrue(repo.observeAll().first().isEmpty())
    }

    @Test
    fun save_acceptsValidNoteWithTags() = runBlocking {
        val id = repo.save(
            Note(
                title = "Заметка",
                body = "Текст",
                tags = "kotlin room-2"
            )
        )

        val saved = repo.get(id)

        assertNotNull(saved)
        assertEquals("kotlin room-2", saved!!.tags)
    }
}
