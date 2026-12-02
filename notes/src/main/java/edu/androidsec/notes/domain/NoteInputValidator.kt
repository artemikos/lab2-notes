package edu.androidsec.notes.domain

object NoteInputValidator {

    const val MAX_TITLE_LENGTH = 100
    const val MAX_BODY_LENGTH = 5_000
    const val MAX_TAGS = 5
    const val MAX_TAG_LENGTH = 20

    enum class Error {
        TITLE_TOO_LONG,
        TITLE_MULTILINE,
        BODY_TOO_LONG,
        TAGS_INVALID,
    }

    fun validateTitle(value: String): Error? = when {
        value.length > MAX_TITLE_LENGTH -> Error.TITLE_TOO_LONG
        '\n' in value || '\r' in value -> Error.TITLE_MULTILINE
        else -> null
    }

    fun validateBody(value: String): Error? =
        if (value.length > MAX_BODY_LENGTH) Error.BODY_TOO_LONG else null

    fun validateTags(value: String): Error? {
        if (value.isEmpty()) return null
        val tags = value.split(' ')
        if (tags.size > MAX_TAGS) return Error.TAGS_INVALID
        val validTag = Regex("[a-z0-9-]{1,$MAX_TAG_LENGTH}")
        return if (tags.all(validTag::matches)) null else Error.TAGS_INVALID
    }

    fun isTagsInputAllowed(value: String): Boolean {
        if (value.isEmpty()) return true
        val candidate = value.removeSuffix(" ")
        if (value.endsWith("  ")) return false
        if (candidate.isEmpty()) return false
        val tags = candidate.split(' ')
        if (tags.size > MAX_TAGS) return false
        return tags.all { tag ->
            tag.length <= MAX_TAG_LENGTH && tag.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }
        }
    }

    fun validate(title: String, body: String, tags: String): List<Error> =
        listOfNotNull(validateTitle(title), validateBody(body), validateTags(tags))
}
