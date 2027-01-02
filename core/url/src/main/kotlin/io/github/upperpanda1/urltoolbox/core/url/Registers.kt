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

    /** The https address of the register for [site], ending with "/", or null when none is listed or could know it. */
    fun addressFor(site: String): String? {
        val name = site.substringBeforeLast('.', "")
        val ending = site.substringAfterLast('.').lowercase()
        // Only countries, by two letters or in their own script, give out names below a second ending. Anywhere else
        // it is a page on somebody's site (foo.pages.dev), and its name is no business of the register's.
        val isRentedPage = '.' in name && ending.length > 2 && !ending.startsWith("xn--")
        return if (name.isEmpty() || ' ' in site || isRentedPage) null else addressOf[ending]
    }

    private companion object {
        const val LIST = "/lists/registers.txt"
    }
}
