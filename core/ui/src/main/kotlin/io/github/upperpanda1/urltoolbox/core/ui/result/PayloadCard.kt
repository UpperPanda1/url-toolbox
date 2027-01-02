package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.shape.SteppedCornerShape
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.UrlTextStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.pixelOutline
import io.github.upperpanda1.urltoolbox.core.ui.R
import io.github.upperpanda1.urltoolbox.core.ui.UrlText
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden

/** The verdict card's sibling for codes that aren't links: the kind's icon and name, then what the code holds. */
@Composable
internal fun PayloadCard(
    look: KindLook,
    rows: List<PayloadRow>,
    modifier: Modifier = Modifier,
    @StringRes note: Int? = null,
) {
    val shape = SteppedCornerShape()
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .border(OUTLINE_WIDTH, MaterialTheme.pixelOutline, shape)
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Icon(look.icon, contentDescription = null)
            Text(
                stringResource(look.name),
                style = MaterialTheme.typography.headlineSmall,
                modifier =
                    Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
            )
        }
        PayloadRows(rows)
        note?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
    }
}

/** The lines alone, for a card that has its own heading. */
@Composable
internal fun PayloadRows(rows: List<PayloadRow>) = rows.forEach { Line(it) }

@Composable
private fun Line(row: PayloadRow) {
    val label = row.label
    if (label == null) {
        Value(row.value, name = "")
        return
    }
    val name = stringResource(label)
    val density = LocalDensity.current
    val style = MaterialTheme.typography.bodyMedium
    if (row.value is RowValue.Link && density.fontScale >= BIG_FONT) {
        // Beside its label a big link would have room for ten letters, and even its domain would be broken up.
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Label(name)
            Value(row.value, name)
        }
        return
    }
    // Grows with the reader's font size, so the names keep fitting. Measured from the text's own size, because
    // Android enlarges big sizes less than small ones.
    val labelWidth = with(density) { style.fontSize.toDp() * LABEL_WIDTH_IN_LETTERS }
    Row(
        Modifier.semantics(mergeDescendants = row.value !is RowValue.Secret) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Label(name, Modifier.width(labelWidth))
        Value(row.value, name, Modifier.weight(1f))
    }
}

@Composable
private fun Label(
    text: String,
    modifier: Modifier = Modifier,
) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier,
)

/** @param name what the line is called, for a button that TalkBack has to tell from others. */
@Composable
private fun Value(
    value: RowValue,
    name: String,
    modifier: Modifier = Modifier,
) {
    val body = MaterialTheme.typography.bodyMedium
    when (value) {
        is RowValue.Plain -> LongText(value.text, body, modifier)
        is RowValue.Code -> LongText(remember(value) { revealHidden(value.text) }, UrlTextStyle, modifier)
        is RowValue.Link ->
            UrlText(value.url, value.registrableDomain, modifier, color = MaterialTheme.colorScheme.onSurface)
        is RowValue.Named -> Text(stringResource(value.text), style = body, modifier = modifier)
        is RowValue.Time -> Text(remember(value) { value.time.asText() }, style = body, modifier = modifier)
        is RowValue.DayOfYear -> Text(remember(value) { value.day.dayAndMonth() }, style = body, modifier = modifier)
        is RowValue.Secret -> Secret(value.text, name, modifier)
    }
}

/** A code can hold pages of text: [COLLAPSED_LINES] lines, and the rest on request. */
@Composable
private fun LongText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var canExpand by remember(text) { mutableStateOf(false) }
    Column(modifier) {
        Text(
            text,
            style = style,
            maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (it.hasVisualOverflow) canExpand = true },
        )
        if (canExpand) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.url_text_show_less else R.string.url_text_show_all))
            }
        }
    }
}

/** Not kept across a rotation on purpose: a password shows only as long as someone is looking at it. */
@Composable
private fun Secret(
    text: String,
    name: String,
    modifier: Modifier = Modifier,
) {
    var shown by remember(text) { mutableStateOf(false) }
    val hidden = stringResource(R.string.result_password_hidden)
    val action = stringResource(if (shown) R.string.fold_hide else R.string.fold_show)
    val actionFor =
        stringResource(
            if (shown) R.string.fold_hide_section else R.string.fold_show_section,
            name,
        )
    Row(modifier) {
        // Always the same number of dots, so they don't give the length away.
        Text(
            if (shown) text else DOTS,
            style = UrlTextStyle,
            modifier = Modifier.weight(1f).semantics { if (!shown) contentDescription = hidden },
        )
        SmallAction(action, actionFor, onClick = { shown = !shown })
    }
}

private const val DOTS = "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022"
private const val COLLAPSED_LINES = 8
private const val LABEL_WIDTH_IN_LETTERS = 5.7f
private const val BIG_FONT = 1.5f
private val OUTLINE_WIDTH = 2.dp
