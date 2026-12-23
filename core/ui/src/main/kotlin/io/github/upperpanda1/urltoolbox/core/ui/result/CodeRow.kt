package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.headline
import io.github.upperpanda1.urltoolbox.core.ui.look
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden
import io.github.upperpanda1.urltoolbox.core.url.webHostOf

/**
 * One code in a list: its kind's icon on a small stepped tile, its title and a line of [details]. A link that
 * needs care shows its warning sign instead of the link icon.
 */
@Composable
fun CodeRow(
    type: ContentType,
    title: String,
    details: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    verdict: Verdict? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = ROW_HEIGHT)
            .padding(horizontal = Spacing.l, vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Box(
            Modifier
                .size(
                    TILE,
                ).background(MaterialTheme.colorScheme.surfaceContainerHigh, SteppedCornerShape(steps = 1)),
            contentAlignment = Alignment.Center,
        ) {
            val warning = verdict?.takeIf { it >= Verdict.CAUTION }?.look()
            Icon(warning?.glyph ?: type.look().icon, contentDescription = warning?.let { stringResource(it.word) })
        }
        Column {
            Text(
                title,
                style = if (type in EXACT_KINDS) UrlTextStyle else MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * A row's title: the site for a link, as written, so a copied name doesn't pass for the real one. Null when nothing
 * names the code; its kind then stands in.
 */
fun Payload.rowTitle(): String? = (if (this is Payload.Link) webHostOf(url) ?: url else headline())?.let(::revealHidden)

/** Kinds whose title is read letter by letter. */
private val EXACT_KINDS =
    setOf(ContentType.URL, ContentType.PHONE, ContentType.PRODUCT, ContentType.GEO, ContentType.EMAIL)
private val TILE = 40.dp
private val ROW_HEIGHT = 56.dp
