package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.headline
import io.github.upperpanda1.urltoolbox.core.ui.Tile
import io.github.upperpanda1.urltoolbox.core.ui.TileRow
import io.github.upperpanda1.urltoolbox.core.ui.look
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden
import io.github.upperpanda1.urltoolbox.core.url.webHostOf

/**
 * One code in a list: its kind's icon, its title and a line of [details]. A link that needs care shows its warning
 * sign instead of the link icon.
 *
 * @param named the title is a name the person gave it, not what the code says.
 * @param selected as in [TileRow], like [onSelect].
 */
@Composable
fun CodeRow(
    type: ContentType,
    title: String,
    details: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    verdict: Verdict? = null,
    label: LabelColor? = null,
    named: Boolean = false,
    selected: Boolean? = null,
    onSelect: (() -> Unit)? = null,
) {
    val warning = verdict?.takeIf { it >= Verdict.CAUTION }?.look()
    TileRow(
        Tile(warning?.glyph ?: type.look().icon, warning?.let { stringResource(it.word) }, label),
        title,
        details,
        onClick,
        modifier,
        exact = !named && type in EXACT_KINDS,
        selected,
        onSelect,
    )
}

/**
 * A row's title: the site for a link, as written, so a copied name doesn't pass for the real one. Null when nothing
 * names the code; its kind then stands in.
 */
fun Payload.rowTitle(): String? = (if (this is Payload.Link) webHostOf(url) ?: url else headline())?.let(::revealHidden)

/** Kinds whose title is read letter by letter. */
private val EXACT_KINDS =
    setOf(ContentType.URL, ContentType.PHONE, ContentType.PRODUCT, ContentType.GEO, ContentType.EMAIL)
