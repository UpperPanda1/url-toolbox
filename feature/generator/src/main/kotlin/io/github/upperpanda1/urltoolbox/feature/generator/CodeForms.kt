package io.github.upperpanda1.urltoolbox.feature.generator

import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity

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

    /** What the code for [kind] says, or null while something it needs is missing. */
    fun payload(kind: CodeKind): Payload? =
        when (kind) {
            CodeKind.TEXT -> null
            CodeKind.WIFI -> wifi()
            CodeKind.CONTACT -> contact()
            CodeKind.EMAIL -> email()
            CodeKind.PHONE -> number(get(FormField.NUMBER))?.let { Payload.Phone(it) }
            CodeKind.MESSAGE -> message()
        }

    /** One of the texts can be a password. */
    override fun toString() = "CodeForms(${texts.keys})"

    private fun filled(field: FormField): String? = get(field).trim().ifEmpty { null }

    /** "WPA" stands for WPA, WPA2 and WPA3 alike, so there is nothing to ask (M4b plan, F1 and F2). */
    private fun wifi(): Payload? {
        val name = filled(FormField.NETWORK) ?: return null
        val password = get(FormField.PASSWORD).ifEmpty { null }
        val security = if (password == null) WifiSecurity.OPEN else WifiSecurity.WPA
        return Payload.Wifi(name, password, security, hiddenNetwork)
    }

    private fun contact(): Payload? {
        val given = filled(FormField.FIRST_NAME)
        val family = filled(FormField.LAST_NAME)
        val company = filled(FormField.COMPANY)
        val name = listOfNotNull(given, family).joinToString(" ").ifEmpty { company } ?: return null
        return Payload.Contact(
            name = name,
            familyName = family,
            givenName = given,
            organization = company,
            // Words beside a number, "ext 5" say, are for the reader of the card and stay as typed.
            phones = listOfNotNull(number(get(FormField.PHONE)) ?: filled(FormField.PHONE)),
            emails = listOfNotNull(address(get(FormField.EMAIL)).ifEmpty { null }),
            urls = listOfNotNull(filled(FormField.WEBSITE)?.let { if (SCHEME.matchesAt(it, 0)) it else "https://$it" }),
        )
    }

    private fun email(): Payload? {
        val to = several(FormField.MAIL_TO).map(::address)
        if (to.isEmpty() || !to.all { MAIL_ADDRESS.matches(it) }) return null
        return Payload.Email(to, subject = filled(FormField.SUBJECT), body = filled(FormField.MAIL_BODY))
    }

    private fun message(): Payload? {
        val to = several(FormField.SMS_TO).map { number(it) ?: return null }
        return if (to.isEmpty()) null else Payload.Sms(to, filled(FormField.SMS_BODY))
    }

    /** People part addresses with commas or semicolons. */
    private fun several(field: FormField) = get(field).split(',', ';').filter { it.isNotBlank() }

    private companion object {
        val LINE_BREAK = Regex("\r\n|\r|\n")
        val MAIL_ADDRESS = Regex("[^\\s@]+@[^\\s@]+")
        val SCHEME = Regex("[A-Za-z][A-Za-z0-9+.-]*://")
    }
}

/** An email address without what comes along when it is copied: `mailto:`, `<` and `>`, invisible marks. */
private fun address(text: String): String =
    text
        .filter { it.category != CharCategory.FORMAT }
        .trim()
        .replaceFirst(Regex("^mailto:", RegexOption.IGNORE_CASE), "")
        .removeSurrounding("<", ">")

/** [text] as one number to dial, or null when it is something else, or more than one. */
private fun number(text: String): String? =
    dialable(text).takeIf { number ->
        number.any { it.isDigit() } && number.all { it.isDigit() || it in DIALLED } && number.count { it == '+' } <= 1
    }

/** What a number has besides digits; `,` and `;` are pauses. */
private const val DIALLED = "+*#-.(),;"

/**
 * A number as phones dial it: no spaces, which a `tel:` link must not have (RFC 3966 §5.1.1), none of the invisible
 * marks that come along when it is copied, and plain digits and dashes for those of other alphabets.
 */
private fun dialable(text: String): String =
    buildString {
        for (c in text) {
            when {
                c.isDigit() -> append(c.digitToInt())
                c.isWhitespace() || c.category == CharCategory.FORMAT -> Unit
                c.category == CharCategory.DASH_PUNCTUATION -> append('-')
                else -> append(c)
            }
        }
    }
