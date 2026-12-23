package io.github.upperpanda1.urltoolbox.core.ui

private const val PART_STARTS = "?&#/"

/**
 * Where [link] holds something [cleaned] doesn't, as ranges of [link], so the card can cross the parts out in
 * place. Null when [cleaned] isn't [link] with parts taken out, such as the target of a redirect wrapper: then
 * there is nothing sensible to cross out.
 */
fun removedParts(
    link: String,
    cleaned: String,
): List<IntRange>? {
    val kept = parts(cleaned).map { cleaned.substring(it).trimStart('?', '&') }
    val removed = mutableListOf<IntRange>()
    var next = 0
    for (part in parts(link)) {
        // The first parameter left moves up behind the "?", so the separator doesn't count.
        if (next < kept.size && link.substring(part).trimStart('?', '&') == kept[next]) next++ else removed += part
    }
    return removed.takeIf { next == kept.size }
}

/** [link] cut before each separator: the address, then every path step, parameter and the fragment. */
private fun parts(link: String): List<IntRange> {
    val starts = listOf(0) + link.indices.filter { it > 0 && link[it] in PART_STARTS }
    return (starts + link.length).zipWithNext { from, to -> from until to }
}
