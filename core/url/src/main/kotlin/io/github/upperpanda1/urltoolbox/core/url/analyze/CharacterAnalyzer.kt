package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl
import io.github.upperpanda1.urltoolbox.core.url.text.HiddenCharacters

/**
 * Checks on the link as written ([ParsedHttpUrl.raw]): hidden and direction-changing characters,
 * encoding tricks in the authority, double encoding in the path, and unusual length.
 */
object CharacterAnalyzer : Analyzer {
    private const val MAX_LENGTH = 200

    /**
     * `%25` followed by an escape for `/`, `\`, `.`, `@` or `:` is a second layer of encoding. In the path it can hide
     * where a link leads. After `?` or `#` it is how a link inside a link has to be written, as sign-in pages do.
     */
    private val doubleEncoded = Regex("%25(?:2f|5c|2e|40|3a)", RegexOption.IGNORE_CASE)

    override fun analyze(url: ParsedHttpUrl): List<Finding> =
        buildList {
            val hidden = hiddenCharacters(url.raw)
            if (hidden.isNotEmpty()) {
                add(Finding(FindingKind.INVISIBLE_OR_BIDI_CHARS, Severity.DANGER, hidden.joinToString { describe(it) }))
            }
            val authority = rawAuthority(url.raw)
            val doubled = doubleEncoded.find(url.raw.takeWhile { it != '?' && it != '#' })
            val trick =
                when {
                    '\\' in authority -> "\\ in the address"
                    '%' in authority -> "encoded characters in the address: $authority"
                    doubled != null -> "double encoding: ${doubled.value}"
                    else -> null
                }
            trick?.let { add(Finding(FindingKind.ENCODED_HOST_OR_PATH_TRICKS, Severity.CAUTION, it)) }
            val length = url.toUrlString().length
            if (length > MAX_LENGTH) add(Finding(FindingKind.VERY_LONG_URL, Severity.INFO, "$length characters"))
        }

    /**
     * The hidden characters in [raw], each once. Joiners after a non-Latin letter are ordinary spelling in
     * Bengali, Persian and others (and in emoji), so outside the host they don't count.
     */
    private fun hiddenCharacters(raw: String): List<Int> {
        val hostEnd = authorityRange(raw).last
        var index = 0
        var previous = 0
        val found = mutableListOf<Int>()
        raw.codePoints().forEach { cp ->
            val spelling =
                cp in JOINERS && index > hostEnd && previous > LAST_ASCII && !HiddenCharacters.isHidden(previous)
            if (HiddenCharacters.isHidden(cp) && !spelling) found += cp
            index += Character.charCount(cp)
            previous = cp
        }
        return found.distinct()
    }

    private fun describe(cp: Int): String = "${HiddenCharacters.token(cp)} ${Character.getName(cp) ?: ""}"

    /** The text between the scheme and the first `/`, `?` or `#`, as written (backslashes included). */
    private fun rawAuthority(raw: String): String = raw.substring(authorityRange(raw))

    private fun authorityRange(raw: String): IntRange {
        val afterScheme = schemePrefix.find(raw)?.let { it.range.last + 1 } ?: 0
        val start = (afterScheme until raw.length).firstOrNull { raw[it] != '/' } ?: raw.length
        val end = (start until raw.length).firstOrNull { raw[it] in "/?#" } ?: raw.length
        return start until end
    }

    private val schemePrefix = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

    /** Zero-width non-joiner and joiner. */
    private val JOINERS = 0x200C..0x200D
    private const val LAST_ASCII = 0x7F
}
