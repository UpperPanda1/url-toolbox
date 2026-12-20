package io.github.upperpanda1.urltoolbox.core.url.lookalike

import kotlin.math.abs
import kotlin.math.min

/**
 * Damerau–Levenshtein distance (optimal string alignment: insertions, deletions, substitutions and
 * swaps of neighbouring characters). Stops early and returns `max + 1` once the distance must exceed
 * [max], so comparing a label with every brand stays cheap.
 */
fun damerauLevenshtein(
    a: String,
    b: String,
    max: Int,
): Int {
    if (abs(a.length - b.length) > max) return max + 1
    var beforePrevious = IntArray(b.length + 1)
    var previous = IntArray(b.length + 1) { it }
    var current = IntArray(b.length + 1)
    for (i in 1..a.length) {
        current[0] = i
        var rowMin = current[0]
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var value = min(min(previous[j] + 1, current[j - 1] + 1), previous[j - 1] + cost)
            if (isSwap(a, b, i, j)) {
                value = min(value, beforePrevious[j - 2] + 1)
            }
            current[j] = value
            rowMin = min(rowMin, value)
        }
        if (rowMin > max) return max + 1
        val recycled = beforePrevious
        beforePrevious = previous
        previous = current
        current = recycled
    }
    return min(previous[b.length], max + 1)
}

/** Whether the characters ending at [i] in [a] and [j] in [b] are a swapped neighbouring pair. */
private fun isSwap(
    a: String,
    b: String,
    i: Int,
    j: Int,
): Boolean = i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]
