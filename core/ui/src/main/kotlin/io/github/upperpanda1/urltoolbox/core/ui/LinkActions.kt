package io.github.upperpanda1.urltoolbox.core.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What a link's or a code's buttons do. */
class LinkActions(
    val open: (String) -> Unit,
    val copy: (String) -> Unit,
    val share: (String) -> Unit,
    /** Copy without Android showing the text on screen, for passwords. */
    val copySecret: (String) -> Unit = copy,
)

/**
 * [LinkActions] that report on [snackbar].
 *
 * @param onOpenLink opens a link in a real browser; false when there is none, and Copy is offered instead.
 */
@Composable
fun rememberLinkActions(
    onOpenLink: (String) -> Boolean,
    snackbar: SnackbarHostState,
): LinkActions {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val copied = stringResource(R.string.link_copied)
    val noBrowser = stringResource(R.string.link_no_browser)
    val copyLabel = stringResource(R.string.link_copy)
    return remember(onOpenLink, snackbar, scope, clipboard, context, copied, noBrowser, copyLabel) {
        val copier = Copier(scope, clipboard, snackbar, copied)
        LinkActions(
            open = { link ->
                if (!onOpenLink(link)) {
                    scope.launch {
                        val answer = snackbar.showSnackbar(noBrowser, actionLabel = copyLabel)
                        if (answer == SnackbarResult.ActionPerformed) copier.copy(link)
                    }
                }
            },
            copy = { copier.copy(it) },
            share = { context.shareText(it) },
            copySecret = { copier.copy(it, secret = true) },
        )
    }
}

private class Copier(
    private val scope: CoroutineScope,
    private val clipboard: Clipboard,
    private val snackbar: SnackbarHostState,
    private val confirmation: String,
) {
    fun copy(
        text: String,
        secret: Boolean = false,
    ) {
        val clip = ClipData.newPlainText(null, text)
        if (secret) clip.description.extras = PersistableBundle().apply { putBoolean(IS_SENSITIVE, true) }
        scope.launch {
            clipboard.setClipEntry(ClipEntry(clip))
            // Android 13 and later confirm a copy themselves; a second message would repeat it.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) snackbar.showSnackbar(confirmation)
        }
    }

    private companion object {
        /** [ClipDescription.EXTRA_IS_SENSITIVE] by value: the constant itself needs Android 13. */
        const val IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
    }
}

private fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
}
