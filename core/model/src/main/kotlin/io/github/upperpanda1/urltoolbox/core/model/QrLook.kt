package io.github.upperpanda1.urltoolbox.core.model

/**
 * How a QR code made here is drawn. Chosen by measuring what scanners read (ui-build-plan.md §7.4). Stored by name:
 * never rename an entry.
 */
enum class QrLook {
    /** Black squares. */
    CLASSIC,

    /** Plum squares, each with a small pink light. */
    CANDY,

    /** Small plum tiles with gaps between them. */
    TILES,
}
