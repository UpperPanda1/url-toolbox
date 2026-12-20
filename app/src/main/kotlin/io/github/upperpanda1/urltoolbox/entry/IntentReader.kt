package io.github.upperpanda1.urltoolbox.entry

import android.content.Intent

/** Reads what [EntryRouter] needs from an intent; the alias names decide which text action it was. */
fun Intent.toIncoming(): IncomingIntent =
    when (action) {
        Intent.ACTION_SEND ->
            IncomingIntent(
                if (type?.startsWith("text/") == true) IncomingKind.SHARE else IncomingKind.OTHER,
                getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            )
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
        else -> IncomingIntent(IncomingKind.OTHER, null)
    }

private const val CLEAN_ACTIVITY = ".CleanTextActivity"
