package io.github.upperpanda1.urltoolbox.core.ui

/**
 * A text on its way to the Check screen.
 *
 * @property trace the reader tapped Trace, next to the name of the server it contacts.
 * @property oneLink the text is a single link, such as a QR code's, and must be read as one. Read like a message, a
 *   link with another one inside could be split, and the trace would contact a server that the button didn't name.
 * @property putBack tracking parts that the person had put back before, by name: they stay in.
 */
data class ToCheck(
    val text: String,
    val trace: Boolean = false,
    val oneLink: Boolean = false,
    val putBack: Set<String> = emptySet(),
)
