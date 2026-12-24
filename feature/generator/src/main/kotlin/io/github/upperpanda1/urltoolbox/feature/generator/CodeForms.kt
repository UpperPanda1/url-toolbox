package io.github.upperpanda1.urltoolbox.feature.generator

import io.github.upperpanda1.urltoolbox.core.model.ContentType

/** What a code can be made of (ui-build-plan.md §8.3), in the order of the screen. */
enum class CodeKind(
    val type: ContentType,
) {
    /** A link or any text, in one field: no form. */
    TEXT(ContentType.TEXT),
    WIFI(ContentType.WIFI),
    CONTACT(ContentType.CONTACT),
    EMAIL(ContentType.EMAIL),
    PHONE(ContentType.PHONE),
    MESSAGE(ContentType.SMS),
}

/**
 * The fields of all forms, in the order of the screen. Each belongs to one kind.
 *
 * @property lines Enter makes a new line in it.
 */
enum class FormField(
    val kind: CodeKind,
    val lines: Boolean = false,
) {
    NETWORK(CodeKind.WIFI),
    PASSWORD(CodeKind.WIFI),
    FIRST_NAME(CodeKind.CONTACT),
    LAST_NAME(CodeKind.CONTACT),
    PHONE(CodeKind.CONTACT),
    EMAIL(CodeKind.CONTACT),
    COMPANY(CodeKind.CONTACT),
    WEBSITE(CodeKind.CONTACT),
    MAIL_TO(CodeKind.EMAIL),
    SUBJECT(CodeKind.EMAIL),
    MAIL_BODY(CodeKind.EMAIL, lines = true),
    NUMBER(CodeKind.PHONE),
    SMS_TO(CodeKind.MESSAGE),
    SMS_BODY(CodeKind.MESSAGE, lines = true),
}

/** What is typed in the forms, all kinds together, so that a look at another kind loses nothing. */
data class CodeForms(
    private val texts: Map<FormField, String> = emptyMap(),
    val hiddenNetwork: Boolean = false,
) {
    operator fun get(field: FormField): String = texts[field].orEmpty()

    /** A one-line field takes no line breaks; a password is often pasted with one at its end. */
    fun with(
        field: FormField,
        text: String,
    ): CodeForms {
        val fits =
            if (field.lines) text.replace(LINE_BREAK, "\n") else text.trimEnd('\r', '\n').replace(LINE_BREAK, " ")
        return copy(texts = texts + (field to fits))
    }

    /** Empties the form of [kind]. */
    fun without(kind: CodeKind): CodeForms =
        CodeForms(texts.filterKeys { it.kind != kind }, hiddenNetwork && kind != CodeKind.WIFI)

    /** One of the texts can be a password. */
    override fun toString() = "CodeForms(${texts.keys})"

    private companion object {
        val LINE_BREAK = Regex("\r\n|\r|\n")
    }
}
