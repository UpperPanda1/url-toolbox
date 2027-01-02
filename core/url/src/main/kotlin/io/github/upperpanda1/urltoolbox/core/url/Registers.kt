package io.github.upperpanda1.urltoolbox.core.url

/** Which register answers for which ending, from IANA's list (scripts/gen_registers.py). Read on first use. */
class Registers {
    private val addressOf: Map<String, String> by lazy {
        val stream = checkNotNull(Registers::class.java.getResourceAsStream(LIST)) { "$LIST missing" }
        stream.bufferedReader().useLines { lines ->
            lines
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .flatMap { line ->
                    val parts = line.split(' ')
                    parts.drop(1).map { ending -> ending to parts.first() }
                }.toMap()
        }
    }

    /** The https address of the register for [site]'s ending, ending with "/", or null when none is listed. */
    fun addressFor(site: String): String? =
        site.takeIf { it.substringBeforeLast('.', "").isNotEmpty() && ' ' !in it }?.let {
            addressOf[it.substringAfterLast('.').lowercase()]
        }

    private companion object {
        const val LIST = "/lists/registers.txt"
    }
}
