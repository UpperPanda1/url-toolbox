package io.github.upperpanda1.urltoolbox.entry

import android.content.ClipboardManager
import android.content.Context
import io.github.upperpanda1.urltoolbox.core.url.MAX_INPUT_CHARS

/**
 * What was copied last, or empty when that is nothing or no text. Android only answers an app whose window has the
 * focus. An address in the clipboard is taken as it is written: reading what is behind it would be another app's file.
 */
fun Context.copiedText(): String {
    val clip = getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }
    val item = clip?.getItemAt(0)
    val text = item?.text ?: item?.uri?.takeIf { it.scheme == "http" || it.scheme == "https" }
    // One character more than the engine reads tells the screen that there was more.
    return text?.toString().orEmpty().take(MAX_INPUT_CHARS + 1)
}
