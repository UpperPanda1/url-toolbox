package io.github.upperpanda1.urltoolbox.entry

import android.content.ClipboardManager
import android.content.Context
import io.github.upperpanda1.urltoolbox.core.url.MAX_INPUT_CHARS

/**
 * What was copied last, or null when that is nothing or no text. Android only answers an app whose window has the focus.
 */
fun Context.copiedText(): String? {
    val clip = getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }
    val text = clip?.getItemAt(0)?.coerceToText(this)?.toString()
    // One character more than the engine reads tells the screen that there was more.
    return text?.takeIf { it.isNotBlank() }?.take(MAX_INPUT_CHARS + 1)
}
