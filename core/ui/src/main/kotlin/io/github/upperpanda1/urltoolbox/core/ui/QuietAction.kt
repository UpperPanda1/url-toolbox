package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/** A line of [QuietAction]s, as under the buttons of a result. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuietWords(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) { content() }

/**
 * What else can be done with a result: a word below its three buttons, never a fourth button (ui-build-plan.md §6.6).
 * Without side padding, so the words line up with the buttons above.
 *
 * @param spoken what TalkBack says instead, where [text] alone wouldn't tell what it is about.
 */
@Composable
fun QuietAction(
    text: String,
    spoken: String? = null,
    onClick: () -> Unit,
) = TextButton(
    onClick,
    // Material makes a button at least 58 dp wide and centres a shorter word in it, out of line with what is above.
    modifier =
        Modifier
            .defaultMinSize(minWidth = 1.dp)
            .semantics { spoken?.let { contentDescription = it } },
    contentPadding = PaddingValues(vertical = Spacing.s),
) { Text(text) }
