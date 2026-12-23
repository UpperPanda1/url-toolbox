package io.github.upperpanda1.urltoolbox.core.url.text

private const val PREFIX = "xn--"

/**
 * [asciiHost] as people read it: each `xn--` label decoded. A label stays as it is when it doesn't decode,
 * hides plain ASCII, or holds a character that can't be seen, so what is shown is never less than the truth.
 *
 * `java.net.IDN` isn't used because it follows the 2003 rules: names with letters those rules map away
 * (`\u00DF`) stay undecoded there, and with them the lookalike checks went blind (`face\u00DFook.com`).
 */
fun toUnicodeHost(asciiHost: String): String = asciiHost.split('.').joinToString(".", transform = ::toUnicodeLabel)

internal fun toUnicodeLabel(label: String): String {
    if (!label.startsWith(PREFIX, ignoreCase = true)) return label
    val decoded = Punycode.decode(label.substring(PREFIX.length)) ?: return label
    val codePoints = decoded.codePoints().toArray()
    val readable =
        codePoints.any { it > Punycode.LAST_ASCII } &&
            codePoints.none {
                HiddenCharacters.isHidden(
                    it,
                ) ||
                    Character.isISOControl(it) ||
                    Character.isWhitespace(it)
            }
    return if (readable) decoded else label
}

/** The decoder of RFC 3492, section 6.2, with the constants of section 5. */
internal object Punycode {
    const val LAST_ASCII = 0x7F
    private const val BASE = 36
    private const val T_MIN = 1
    private const val T_MAX = 26
    private const val SKEW = 38
    private const val DAMP = 700
    private const val INITIAL_BIAS = 72
    private const val INITIAL_N = 0x80
    private const val LETTERS = 26

    /** The text [code] stands for (without the `xn--`), or null when it isn't valid Punycode. */
    @Suppress("ReturnCount") // One early return per way the input can be broken, as in the RFC.
    fun decode(code: String): String? {
        if (code.isEmpty() || code.any { it.code > LAST_ASCII }) return null
        val delimiter = code.lastIndexOf('-')
        val output = code.substring(0, maxOf(delimiter, 0)).map { it.code }.toMutableList()
        var position = if (delimiter > 0) delimiter + 1 else 0
        var n = INITIAL_N
        var bias = INITIAL_BIAS
        var i = 0
        while (position < code.length) {
            val start = i
            var weight = 1
            var k = BASE
            while (true) {
                val digit = code.getOrNull(position++)?.let(::digitOf) ?: return null
                i = addExact(i, digit, weight) ?: return null
                val threshold = (k - bias).coerceIn(T_MIN, T_MAX)
                if (digit < threshold) break
                weight = addExact(0, weight, BASE - threshold) ?: return null
                k += BASE
            }
            val length = output.size + 1
            bias = adapt(i - start, length, first = start == 0)
            n += i / length
            i %= length
            if (!Character.isValidCodePoint(n) || n in SURROGATES) return null
            output.add(i++, n)
        }
        return buildString { output.forEach(::appendCodePoint) }
    }

    /** `a + b * c`, or null when it doesn't fit an Int. */
    private fun addExact(
        a: Int,
        b: Int,
        c: Int,
    ): Int? = (a + b.toLong() * c).takeIf { it <= Int.MAX_VALUE }?.toInt()

    private fun digitOf(c: Char): Int? =
        when (c) {
            in 'a'..'z' -> c - 'a'
            in 'A'..'Z' -> c - 'A'
            in '0'..'9' -> c - '0' + LETTERS
            else -> null
        }

    private fun adapt(
        change: Int,
        length: Int,
        first: Boolean,
    ): Int {
        var delta = if (first) change / DAMP else change / 2
        delta += delta / length
        var k = 0
        while (delta > (BASE - T_MIN) * T_MAX / 2) {
            delta /= BASE - T_MIN
            k += BASE
        }
        return k + (BASE - T_MIN + 1) * delta / (delta + SKEW)
    }

    private val SURROGATES = 0xD800..0xDFFF
}
