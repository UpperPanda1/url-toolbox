package io.github.upperpanda1.urltoolbox.core.url.lookalike

/**
 * Words that phishing sites put next to a brand's name. On their own they mean nothing; beside a brand on an
 * address that isn't the brand's, they are how most imitations are built ("combosquatting", which Kintis et
 * al., 2017, found about a hundred times as common as misspellings).
 */
internal object PhishingWords {
    /** Clear enough to count even beside a brand that is an ordinary word (`applesupport`). */
    val strict =
        setOf(
            "login",
            "logon",
            "signin",
            "verify",
            "verification",
            "support",
            "billing",
            "account",
            "accounts",
            "secure",
            "unlock",
        )

    private val account =
        strict +
            setOf(
                "security",
                "secured",
                "auth",
                "id",
                "update",
                "confirm",
                "validation",
                "recovery",
                "recover",
                "reset",
                "alert",
                "alerts",
                "notice",
                "protection",
                "password",
                "suspended",
                "restore",
            )

    private val service =
        setOf(
            "help",
            "helpdesk",
            "service",
            "services",
            "payment",
            "payments",
            "wallet",
            "refund",
            "refunds",
            "center",
            "centre",
        )

    private val delivery =
        setOf(
            "parcel",
            "parcels",
            "package",
            "delivery",
            "deliveries",
            "tracking",
            "track",
            "shipment",
            "shipping",
            "customs",
            "redelivery",
        )

    /** Counted as a hyphen-separated part of a name (`paypal-login`, `dhl-parcel`). */
    val hyphenated = account + service + delivery

    /** Counted only when joined on without a hyphen, where they have no other meaning. */
    private val joined =
        hyphenated +
            setOf("my", "www", "online", "web", "com", "official", "customer", "claim", "bonus", "gift", "airdrop")

    /** Whether [text] is one or more of the joined words and nothing else, plurals included. */
    fun madeOf(text: String): Boolean {
        val reachable = BooleanArray(text.length + 1)
        reachable[0] = true
        for (end in 1..text.length) {
            reachable[end] =
                (0 until end).any { start ->
                    reachable[start] &&
                        text.substring(start, end).let { it in joined || it.removeSuffix("s") in joined }
                }
        }
        return text.isNotEmpty() && reachable[text.length]
    }
}
