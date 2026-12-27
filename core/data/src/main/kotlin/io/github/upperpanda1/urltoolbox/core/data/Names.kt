package io.github.upperpanda1.urltoolbox.core.data

import java.text.BreakIterator
import java.text.Normalizer

/** The longest name of a folder, tag or label. */
const val MAX_NAME = 40

/**
 * What is stored of a name someone typed: one line without invisible marks, at most [MAX_NAME] letters. Empty when
 * nothing of it can be seen.
 */
fun cleanName(typed: String): String {
    val line =
        Normalizer
            .normalize(typed.replace(UNSEEN, "").replace(SPACES, " "), Normalizer.Form.NFC)
            .trim()
    return if (line.all { it in JOINERS || it == ' ' }) "" else line.cut().trimEnd()
}

/** The tags in what was typed, parted by commas. A `#` before a tag is only how some write it. */
fun tagNames(typed: String): List<String> =
    typed
        .split(COMMAS)
        .map { cleanName(it.trim().removePrefix("#")) }
        .filter { it.isNotEmpty() }
        .fold(emptyList()) { names, name -> if (names.any { sameName(it, name) }) names else names + name }

/** Whether two clean names are the same to a person: capitals make no difference, in any alphabet that has them. */
fun sameName(
    a: String,
    b: String,
): Boolean = nameKey(a) == nameKey(b)

/** The same for all clean names that are the [same][sameName], for looking one up among many. */
fun nameKey(name: String): String = String(CharArray(name.length) { name[it].uppercaseChar().lowercaseChar() })

/** A text without capitals and accents, for comparing what is typed with what is stored in any alphabet. */
fun foldForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()

/** Whether a search for [typed] finds what is called [name]: by its beginning. */
fun nameBegins(
    name: String,
    typed: String,
): Boolean {
    val beginning = foldForSearch(typed.trim())
    return beginning.isNotEmpty() && foldForSearch(name).startsWith(beginning)
}

/** Never in the middle of what is one letter to the eye, such as an emoji of several parts. */
private fun String.cut(): String {
    if (codePointCount(0, length) <= MAX_NAME) return this
    val limit = offsetByCodePoints(0, MAX_NAME)
    val letters = BreakIterator.getCharacterInstance().also { it.setText(this) }
    val end = if (letters.isBoundary(limit)) limit else letters.preceding(limit)
    return take(if (end > 0) end else limit)
}

/** Written out, because Java and Android don't agree on what `\s` covers. */
private val SPACES = Regex("[\\t-\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000]+")
private val ACCENTS = Regex("\\p{Mn}+")
private val COMMAS = Regex("[,\\u060C\\u3001\\uFF0C]")

/** Control characters other than tabs and line breaks, and marks that turn or hide text. */
private val UNSEEN =
    Regex("[\\u0000-\\u0008\\u000E-\\u001F\\u007F-\\u009F\\u200B\\u200E\\u200F\\u202A-\\u202E\\u2060-\\u2069\\uFEFF]")

/** Bengali, Arabic and emoji need these between letters. */
private const val JOINERS = "\u200C\u200D"
