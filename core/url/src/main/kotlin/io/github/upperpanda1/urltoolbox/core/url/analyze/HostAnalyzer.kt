package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl
import io.github.upperpanda1.urltoolbox.core.url.lookalike.Confusables
import java.lang.Character.UnicodeScript

/** Checks on the authority: user info, IP hosts, private addresses, ports, punycode, scripts, depth. */
class HostAnalyzer : Analyzer {
    override fun analyze(url: ParsedHttpUrl): List<Finding> =
        buildList {
            url.userInfo?.let { add(Finding(FindingKind.USERINFO_DECEPTION, Severity.DANGER, "$it@")) }
            val ip = parseHostIp(url.asciiHost)
            if (ip != null) add(Finding(FindingKind.IP_LITERAL_HOST, Severity.CAUTION, ip.toString()))
            if (ip?.isPrivate() == true || (ip == null && isLocalName(url.asciiHost))) {
                add(Finding(FindingKind.PRIVATE_ADDRESS, Severity.CAUTION, ip?.toString() ?: url.asciiHost))
            }
            if (!url.isDefaultPort) add(Finding(FindingKind.NON_STANDARD_PORT, Severity.INFO, ":${url.port}"))
            if (ip == null) addAll(nameFindings(url))
        }

    private fun nameFindings(url: ParsedHttpUrl): List<Finding> =
        buildList {
            val asciiLabels = url.asciiHost.split('.')
            val unicodeLabels = url.unicodeHost.split('.')
            if (asciiLabels.any { it.startsWith(PUNYCODE_PREFIX) }) {
                val severity = if (unicodeLabels.all(::looksLikeItself)) Severity.INFO else Severity.CAUTION
                add(Finding(FindingKind.PUNYCODE_HOST, severity, "${url.unicodeHost} (${url.asciiHost})"))
            }
            unicodeLabels.forEach { label ->
                val scripts = scriptsOf(label)
                if (scripts.size > 1 && ALLOWED_SCRIPT_MIXES.none { it.containsAll(scripts) }) {
                    add(
                        Finding(
                            FindingKind.MIXED_SCRIPT_LABEL,
                            Severity.DANGER,
                            label,
                        ),
                    )
                }
            }
            fakeEnding(url)?.let { add(Finding(FindingKind.FAKE_ENDING, Severity.CAUTION, it)) }
            if (asciiLabels.size > MAX_LABELS) {
                add(Finding(FindingKind.EXCESSIVE_SUBDOMAINS, Severity.INFO, "${asciiLabels.size} parts"))
            }
        }

    /**
     * Whether an international label can be taken as read: it decoded, holds only letters, digits and
     * hyphens, and isn't made entirely of letters that pass for Latin ones, such as "scope" in Cyrillic. An
     * honest name in another language is nothing to warn about.
     */
    private fun looksLikeItself(label: String): Boolean {
        if (label.startsWith(PUNYCODE_PREFIX)) return false
        val codePoints = label.codePoints().toArray()
        val ascii = codePoints.all { it <= LAST_ASCII }
        return ascii ||
            (codePoints.all(::isNameCharacter) && Confusables.skeleton(label).any { it.code > LAST_ASCII })
    }

    /**
     * The address the name pretends to be (`usps.com` in `usps.com-track.top`), or null. The real site's own
     * name then starts with a well-known ending and a hyphen. On 2026-12-23 one in twenty links in a public phishing
     * feed did that, and almost no honest site. Endings that are also cloud regions (`eu-west`) aren't listed.
     */
    private fun fakeEnding(url: ParsedHttpUrl): String? {
        val site = url.registrableDomain ?: return null
        val ending = site.substringBefore('-', "")
        val before =
            url.asciiHost
                .removeSuffix(site)
                .trimEnd('.')
                .substringAfterLast('.')
        return if (ending in FAKED_ENDINGS &&
            before.isNotEmpty() &&
            before !in ORDINARY_PREFIXES
        ) {
            "$before.$ending"
        } else {
            null
        }
    }

    private fun isNameCharacter(cp: Int): Boolean =
        cp == '-'.code || Character.isLetterOrDigit(cp) || Character.getType(cp).toByte() in MARKS

    /** A name without a dot (`https://intranet/`) only resolves on the network it's used in. */
    private fun isLocalName(host: String): Boolean = '.' !in host || LOCAL_SUFFIXES.any { host.endsWith(it) }

    private fun scriptsOf(label: String): Set<UnicodeScript> =
        label
            .codePoints()
            .toArray()
            .map { UnicodeScript.of(it) }
            .filterNot { it == UnicodeScript.COMMON || it == UnicodeScript.INHERITED }
            .toSortedSet()

    private companion object {
        const val PUNYCODE_PREFIX = "xn--"
        const val LAST_ASCII = 0x7F
        val FAKED_ENDINGS =
            setOf(
                "com",
                "net",
                "org",
                "gov",
                "edu",
                "info",
                "co",
                "au",
                "br",
                "ch",
                "de",
                "es",
                "fr",
                "jp",
                "nl",
                "pl",
                "ru",
                "uk",
            )
        val ORDINARY_PREFIXES = setOf("www", "m")
        val MARKS = setOf(Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK)

        /** Names that only resolve on a local network (RFC 6761, RFC 6762, RFC 8375) or by common home use. */
        val LOCAL_SUFFIXES = listOf(".localhost", ".local", ".lan", ".home.arpa", ".internal")

        /** More than this many labels in total counts as unusually deep (url-safety-engine.md §3). */
        const val MAX_LABELS = 4

        /** UTS #39 "highly restrictive": one script, or Latin with these East Asian combinations. */
        val ALLOWED_SCRIPT_MIXES =
            listOf(
                setOf(UnicodeScript.LATIN, UnicodeScript.HAN, UnicodeScript.HIRAGANA, UnicodeScript.KATAKANA),
                setOf(UnicodeScript.LATIN, UnicodeScript.HAN, UnicodeScript.BOPOMOFO),
                setOf(UnicodeScript.LATIN, UnicodeScript.HAN, UnicodeScript.HANGUL),
            )
    }
}
