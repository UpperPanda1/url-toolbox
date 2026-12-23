package io.github.upperpanda1.urltoolbox.feature.scanner.camera

/**
 * Lets at most one camera frame through per [intervalMs]. The camera delivers about 30 a second; reading every one
 * would keep a processor core busy for no gain a person could notice (ui-build-plan.md §5.8).
 */
class FrameGate(
    private val intervalMs: Long = INTERVAL_MS,
) {
    private var lastPassed: Long? = null

    /** @param now a clock that never goes back, in milliseconds. */
    fun pass(now: Long): Boolean {
        val last = lastPassed
        if (last != null && now - last < intervalMs) return false
        lastPassed = now
        return true
    }

    companion object {
        const val INTERVAL_MS = 100L
    }
}
