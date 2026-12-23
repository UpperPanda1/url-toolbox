package io.github.upperpanda1.urltoolbox.feature.scanner

/** What stands between the reader and the camera (ui-build-plan.md §5.3). */
enum class CameraAccess {
    /** Allowed: the camera shows. */
    Ready,

    /** Not asked yet, or refused once: Android will show its question. */
    Ask,

    /** Refused for good, or Android's question was closed; it can't be told apart (M2b plan, F7). */
    Off,

    /** The device has no camera. */
    Missing,
}

/**
 * @param refused true once Android has answered no to a request made on this screen.
 * @param canExplain Android's "should show a rationale": true after one refusal, false before any and after the last.
 */
fun cameraAccess(
    hasCamera: Boolean,
    granted: Boolean,
    refused: Boolean,
    canExplain: Boolean,
): CameraAccess =
    when {
        !hasCamera -> CameraAccess.Missing
        granted -> CameraAccess.Ready
        refused && !canExplain -> CameraAccess.Off
        else -> CameraAccess.Ask
    }
