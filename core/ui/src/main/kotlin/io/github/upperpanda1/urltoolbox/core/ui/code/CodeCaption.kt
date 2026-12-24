package io.github.upperpanda1.urltoolbox.core.ui.code

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.headline
import io.github.upperpanda1.urltoolbox.core.ui.UrlText
import io.github.upperpanda1.urltoolbox.core.ui.result.look
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden

/**
 * One line that says what a code holds: a link, the first line of a text, or its kind and name. It is shown under the
 * code, read aloud and used as the title when sharing, so it never has a password.
 *
 * @param kind the name of this kind of code, "Wi-Fi" say.
 */
internal fun Payload.caption(kind: String): String {
    val name = headline()?.let(::revealHidden)
    val line =
        when (this) {
            is Payload.Link, is Payload.Text -> name.orEmpty()
            else -> listOfNotNull(kind, name).joinToString(" \u00B7 ")
        }
    if (line.length <= MAX_CAPTION) return line
    // Not between the two halves of an emoji.
    val room = MAX_CAPTION - 1
    return line.substring(0, if (line[room - 1].isHighSurrogate()) room - 1 else room) + '\u2026'
}

@Composable
fun Payload.caption(): String = caption(stringResource(type.look().name))

/** The caption as it stands under a code; a link with its domain in bold, as everywhere. */
@Composable
internal fun CodeCaption(
    payload: Payload,
    registrableDomain: String?,
    modifier: Modifier = Modifier,
) {
    if (payload is Payload.Link) {
        UrlText(payload.url, registrableDomain, modifier, color = MaterialTheme.colorScheme.onSurface)
    } else {
        Text(
            payload.caption(),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
    }
}

private const val MAX_CAPTION = 100
