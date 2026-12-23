package io.github.upperpanda1.urltoolbox.core.url.lookalike

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * An often-imitated brand and its official domains.
 *
 * @property word true when the brand name is an ordinary word (apple, booking, target): such brands
 *   are matched only by look-alike characters, or with a login-style word or their own domain in
 *   the link, because the plain word appears in countless honest names.
 * @property selfHosted true for software that organisations run on their own addresses (`gitlab.gnome.org`),
 *   so the name in front of someone else's domain is ordinary.
 * @property unlike honest words a letter or two away from the name (`cloud` and icloud, `finance` and binance),
 *   which are never misspellings of it. Found by running the web's most visited sites through the engine.
 */
@Serializable
data class Brand(
    val brand: String,
    val domains: Set<String>,
    val word: Boolean = false,
    val selfHosted: Boolean = false,
    val unlike: Set<String> = emptySet(),
)

/** Brands with their official registrable domains and precomputed skeletons. */
class BrandIndex(
    brands: List<Brand>,
) {
    internal class Entry(
        val brand: Brand,
        val skeleton: String,
        val officialDomains: Set<String>,
    ) {
        /** The address the reader is told about: the brand's `.com` when it has one, else its first domain. */
        val mainDomain: String =
            brand.domains.firstOrNull { it == "${brand.brand}.com" } ?: brand.domains.firstOrNull() ?: brand.brand
    }

    internal val entries: List<Entry> =
        brands.map { brand ->
            Entry(brand, Confusables.skeleton(brand.brand), brand.domains.map(::registrable).toSet())
        }

    /** Every official registrable domain of every brand. */
    internal val officialDomains: Set<String> = entries.flatMap { it.officialDomains }.toSet()

    val size: Int get() = entries.size

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** The curated list in `lists/brands.json`. */
        fun bundled(): BrandIndex {
            val text =
                checkNotNull(BrandIndex::class.java.getResourceAsStream("/lists/brands.json")) { "brands.json missing" }
                    .bufferedReader()
                    .use { it.readText() }
            return BrandIndex(json.decodeFromString<List<Brand>>(text))
        }

        private fun registrable(domain: String): String =
            "https://$domain".toHttpUrlOrNull()?.topPrivateDomain() ?: domain.lowercase()
    }
}
