package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl

/**
 * Checks on the link as written ([ParsedHttpUrl.raw]): hidden and direction-changing characters,
 * encoding tricks in the authority, double encoding, and unusual length.
 */
object CharacterAnalyzer : Analyzer {
    private const val MAX_LENGTH = 200

    /** Invisible and direction-changing characters (url-safety-engine.md §3, plus soft hyphen and U+2060–2064). */
    private val hiddenRanges =
        listOf(
            0x200B..0x200F,
            0x202A..0x202E,
            0x2060..0x2064,
            0x2066..0x2069,
            0xFEFF..0xFEFF,
            0x00AD..0x00AD,
        )

    private fun isHidden(cp: Int): Boolean = hiddenRanges.any { cp in it }

    /** `%25` followed by an escape for `/`, `\`, `.`, `@` or `:` is a second layer of encoding. */
    private val doubleEncoded = Regex("%25(?:2f|5c|2e|40|3a)", RegexOption.IGNORE_CASE)

    override fun analyze(url: ParsedHttpUrl): List<Finding> =
        buildList {
            val hidden =
                url.raw
                    .codePoints()
                    .toArray()
                    .filter(::isHidden)
                    .distinct()
            if (hidden.isNotEmpty()) {
                add(Finding(FindingKind.INVISIBLE_OR_BIDI_CHARS, Severity.DANGER, hidden.joinToString { describe(it) }))
            }
            val authority = rawAuthority(url.raw)
            val trick =
                when {
                    '\\' in authority -> "\\ in the address"
                    '%' in authority -> "encoded characters in the address: $authority"
                    doubleEncoded.containsMatchIn(url.raw) -> "double encoding: ${doubleEncoded.find(url.raw)!!.value}"
                    else -> null
                }
            trick?.let { add(Finding(FindingKind.ENCODED_HOST_OR_PATH_TRICKS, Severity.CAUTION, it)) }
            val length = url.toUrlString().length
            if (length > MAX_LENGTH) add(Finding(FindingKind.VERY_LONG_URL, Severity.INFO, "$length characters"))
        }

    private fun describe(cp: Int): String = "U+%04X %s".format(cp, Character.getName(cp) ?: "")

    /** The text between the scheme and the first `/`, `?` or `#`, as written (backslashes included). */
    private fun rawAuthority(raw: String): String {
        val afterScheme = Regex("^[A-Za-z][A-Za-z0-9+.-]*:").find(raw)?.let { raw.substring(it.range.last + 1) } ?: raw
        return afterScheme.trimStart('/').takeWhile { it != '/' && it != '?' && it != '#' }
    }
}
