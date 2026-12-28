package io.github.upperpanda1.urltoolbox.core.url.lookalike

import java.text.Normalizer

/** Brand names shorter than this are too common as parts of other words to match on their own. */
internal const val MIN_BRAND_LENGTH = 4

/** Shorter names are one letter away from too many honest words to look for misspellings. */
internal const val MIN_TYPO_LENGTH = 6

/** One label of the host as people read it, with what the checks need worked out once. */
internal class Label(
    val text: String,
) {
    val parts: List<Part> = text.split('-').filter { it.isNotEmpty() }.map(::Part)
    val whole = Part(text)
    val hasPhishingWord = parts.any { it.text in PhishingWords.hyphenated }

    /** Two parts or more, next to each other, read as one word: `wells-fargo-login` has `wellsfargo` in it. */
    private val joinedParts: Set<String> =
        parts.indices
            .flatMap { from -> (from + 2..parts.size).map { to -> parts.subList(from, to) } }
            .map { run -> run.joinToString("") { it.text } }
            .filterTo(mutableSetOf()) { it.length >= MIN_TYPO_LENGTH }

    /** Whether the brand is in it with hyphens inside. Ordinary words and short names come together by chance. */
    fun hidesInHyphens(brand: Brand): Boolean =
        brand.brand in joinedParts && !brand.word && !brand.selfHosted && (!brand.compound || hasPhishingWord)
}

internal class Part(
    val text: String,
) {
    val skeleton = Confusables.skeleton(text)

    /** Without accents: `ébay` reads as `ebay`. */
    val plain: String =
        if (text.all { it.code < FIRST_ACCENT }) {
            text
        } else {
            Normalizer
                .normalize(
                    text,
                    Normalizer.Form.NFD,
                ).replace(accents, "")
        }

    val typoMapped = TYPO_MAP.entries.fold(text) { mapped, (from, to) -> mapped.replace(from, to) }

    /** Not the brand's name, but the same to the eye: look-alike letters, or accents added. */
    fun looksLike(entry: BrandIndex.Entry): Boolean =
        text != entry.brand.brand && (skeleton == entry.skeleton || plain == entry.brand.brand)

    /** Edits between this part and a brand name long enough for typo checks, or null when too far. */
    fun typoEdits(brand: Brand): Int? {
        val name = brand.brand
        if (name.length < MIN_TYPO_LENGTH || text == name || text in brand.unlike) return null
        val maxEdits = if (name.length <= SHORT_BRAND_LENGTH) 1 else 2
        return damerauLevenshtein(typoMapped, name, maxEdits).takeIf { it <= maxEdits }
    }

    private companion object {
        const val SHORT_BRAND_LENGTH = 8
        const val FIRST_ACCENT = 0x80
        val accents = Regex("\\p{Mn}+")
        val TYPO_MAP = linkedMapOf("rn" to "m", "vv" to "w", "0" to "o", "1" to "l")
    }
}
