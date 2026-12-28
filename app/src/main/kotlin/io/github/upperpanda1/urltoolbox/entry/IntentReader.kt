package io.github.upperpanda1.urltoolbox.entry

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** What the shortcuts of the app's icon and the tile ask for; res/xml/shortcuts.xml has the same words. */
const val ACTION_SCAN = "io.github.upperpanda1.urltoolbox.action.SCAN"
const val ACTION_CHECK_COPIED = "io.github.upperpanda1.urltoolbox.action.CHECK_COPIED"
const val ACTION_NEW_CODE = "io.github.upperpanda1.urltoolbox.action.NEW_CODE"

/** Reads what [EntryRouter] needs from an intent; the alias names decide which text action it was. */
fun Intent.toIncoming(): IncomingIntent =
    withoutFlags().copy(again = flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0)

private fun Intent.withoutFlags(): IncomingIntent =
    when (action) {
        Intent.ACTION_SEND -> toShared()
        Intent.ACTION_VIEW -> IncomingIntent(IncomingKind.VIEW, dataString)
        Intent.ACTION_PROCESS_TEXT ->
            IncomingIntent(
                if (component?.className?.endsWith(CLEAN_ACTIVITY) ==
                    true
                ) {
                    IncomingKind.CLEAN_SELECTION
                } else {
                    IncomingKind.CHECK_SELECTION
                },
                getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString(),
                readOnly = getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false),
            )
        ACTION_SCAN -> IncomingIntent(IncomingKind.SCAN, null)
        ACTION_CHECK_COPIED -> IncomingIntent(IncomingKind.CHECK_COPIED, null)
        ACTION_NEW_CODE -> IncomingIntent(IncomingKind.NEW_CODE, null)
        else -> IncomingIntent(IncomingKind.OTHER, null)
    }

private fun Intent.toShared(): IncomingIntent =
    when (type?.substringBefore('/')) {
        "text" -> IncomingIntent(IncomingKind.SHARE, getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
        // Also when words come with it: a picture with a code in it says more than its caption.
        "image" ->
            IncomingIntent(
                IncomingKind.PICTURE,
                IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)?.toString(),
            )
        else -> IncomingIntent(IncomingKind.OTHER, null)
    }

private const val CLEAN_ACTIVITY = ".CleanTextActivity"
