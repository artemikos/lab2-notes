package edu.androidsec.notes.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteInputValidatorTest {

    @Test
    fun title_accepts_empty_and_up_to_100_characters() {
        assertNull(NoteInputValidator.validateTitle(""))
        assertNull(NoteInputValidator.validateTitle("Заголовок"))
        assertNull(NoteInputValidator.validateTitle("a".repeat(100)))
    }

    @Test
    fun title_rejects_more_than_100_characters() {
        assertEquals(
            NoteInputValidator.Error.TITLE_TOO_LONG,
            NoteInputValidator.validateTitle("a".repeat(101)),
        )
    }

    @Test
    fun title_rejects_line_breaks() {
        assertEquals(
            NoteInputValidator.Error.TITLE_MULTILINE,
            NoteInputValidator.validateTitle("первая\nвторая"),
        )
    }

    @Test
    fun body_accepts_up_to_5000_characters() {
        assertNull(NoteInputValidator.validateBody("текст"))
        assertNull(NoteInputValidator.validateBody("x".repeat(5_000)))
    }

    @Test
    fun body_rejects_more_than_5000_characters() {
        assertEquals(
            NoteInputValidator.Error.BODY_TOO_LONG,
            NoteInputValidator.validateBody("x".repeat(5_001)),
        )
    }

    @Test
    fun tags_accept_valid_values() {
        assertNull(NoteInputValidator.validateTags(""))
        assertNull(NoteInputValidator.validateTags("android"))
        assertNull(NoteInputValidator.validateTags("android lab-3 task42"))
        assertNull(NoteInputValidator.validateTags("a".repeat(20)))
    }

    @Test
    fun tags_reject_invalid_symbols_and_empty_tokens() {
        assertEquals(NoteInputValidator.Error.TAGS_INVALID, NoteInputValidator.validateTags("Android"))
        assertEquals(NoteInputValidator.Error.TAGS_INVALID, NoteInputValidator.validateTags("one_two"))
        assertEquals(NoteInputValidator.Error.TAGS_INVALID, NoteInputValidator.validateTags("one  two"))
        assertEquals(NoteInputValidator.Error.TAGS_INVALID, NoteInputValidator.validateTags("тег"))
    }

    @Test
    fun tags_reject_more_than_five_tags() {
        assertEquals(
            NoteInputValidator.Error.TAGS_INVALID,
            NoteInputValidator.validateTags("one two three four five six"),
        )
    }

    @Test
    fun tags_reject_tag_longer_than_20_characters() {
        assertEquals(
            NoteInputValidator.Error.TAGS_INVALID,
            NoteInputValidator.validateTags("a".repeat(21)),
        )
    }

    @Test
    fun tag_input_allows_one_trailing_separator_while_typing() {
        assertEquals(true, NoteInputValidator.isTagsInputAllowed("android "))
        assertEquals(true, NoteInputValidator.isTagsInputAllowed("android lab"))
        assertEquals(false, NoteInputValidator.isTagsInputAllowed("android  "))
        assertEquals(true, NoteInputValidator.isTagsInputAllowed("android "))
    }
}
