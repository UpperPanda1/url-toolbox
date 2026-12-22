package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.MAX_LIST
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser.orNull

/** MECARD, BIZCARD (ZXing wiki) and vCard 2.1, 3.0 and 4.0 (RFC 6350). */
internal object ContactParser {
    fun parseMecard(rest: String): Payload.Contact? {
        val f = KeyedFields.read(rest)
        // MECARD writes the name as "Family,Given".
        val nameParts = f.first("N")?.split(',', limit = 2)
        val family = nameParts?.getOrNull(0).orNull()
        val given = nameParts?.getOrNull(1).orNull()
        return contact(
            Payload.Contact(
                name = displayName(given, family),
                familyName = if (given != null) family else null,
                givenName = given,
                organization = f.first("ORG").orNull(),
                phones = f.values("TEL"),
                emails = f.values("EMAIL"),
                urls = f.values("URL"),
                address = f.first("ADR").orNull(),
                note = f.first("NOTE").orNull(),
            ),
        )
    }

    fun parseBizcard(rest: String): Payload.Contact? {
        val f = KeyedFields.read(rest)
        val given = f.first("N").orNull()
        val family = f.first("X").orNull()
        return contact(
            Payload.Contact(
                name = displayName(given, family),
                familyName = family,
                givenName = given,
                organization = f.first("C").orNull(),
                title = f.first("T").orNull(),
                phones = (f.values("B") + f.values("M") + f.values("F")).take(MAX_LIST),
                emails = f.values("E"),
                address = f.first("A").orNull(),
            ),
        )
    }

    fun parseVcard(text: String): Payload.Contact? {
        val lines = ContentLines.read(text)

        fun first(name: String) = lines.firstOrNull { it.name == name }

        fun all(name: String) = lines.filter { it.name == name }.mapNotNull { it.text().orNull() }.take(MAX_LIST)
        val n = first("N")?.components()
        val family = n?.getOrNull(0).orNull()
        val given = n?.getOrNull(1).orNull()
        val formatted = first("FN")?.text().orNull()
        return contact(
            Payload.Contact(
                name = formatted ?: displayName(given, family),
                familyName = family,
                givenName = given,
                organization = first("ORG")?.components()?.firstOrNull().orNull(),
                title = first("TITLE")?.text().orNull(),
                phones = all("TEL").map { it.removePrefix("tel:").removePrefix("TEL:") },
                emails = all("EMAIL").map { it.removePrefix("mailto:") },
                urls = all("URL"),
                address =
                    first("ADR")
                        ?.components()
                        ?.mapNotNull { it.orNull() }
                        ?.joinToString(", ")
                        .orNull(),
                note = first("NOTE")?.text().orNull(),
            ),
        )
    }

    private fun KeyedFields.values(key: String) = all(key).mapNotNull { it.value.orNull() }.take(MAX_LIST)

    private fun displayName(
        given: String?,
        family: String?,
    ): String? = listOfNotNull(given, family).joinToString(" ").orNull()

    /** A card with nothing a person could use isn't a contact. */
    private fun contact(c: Payload.Contact): Payload.Contact? {
        val useful =
            c.name != null ||
                c.organization != null ||
                c.phones.isNotEmpty() ||
                c.emails.isNotEmpty() ||
                c.urls.isNotEmpty() ||
                c.address != null
        return if (useful) c else null
    }
}
