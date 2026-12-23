package io.github.upperpanda1.urltoolbox.feature.scanner

/**
 * Decides whether a code in view is a new scan (plan review N10). When a result is closed the code is usually still
 * in front of the camera; without this it would open again at once and count as another scan. The same content
 * is ignored until it has been out of view for [goneAfterMs].
 */
class RescanRule(
    private val goneAfterMs: Long = GONE_AFTER_MS,
) {
    private var last: String? = null
    private var lastSeen = 0L

    /** @return true when [text] is a new scan. */
    fun accept(
        text: String,
        now: Long,
    ): Boolean {
        val stillThere = text == last && now - lastSeen < goneAfterMs
        last = text
        lastSeen = now
        return !stillThere
    }

    /** The camera starts again after a result: what it shows first may be the code just read. */
    fun resume(now: Long) {
        lastSeen = now
    }

    /** True while the last code hasn't been out of view long enough to scan it again. */
    fun isWaiting(now: Long): Boolean = last != null && now - lastSeen < goneAfterMs

    companion object {
        const val GONE_AFTER_MS = 1_500L
    }
}
