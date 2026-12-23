package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/**
 * What else can be done with a result: a word below its three buttons, never a fourth button (ui-build-plan.md §6.6).
 * Without side padding, so the words line up with the buttons above.
 */
@Composable
fun QuietAction(
    text: String,
    onClick: () -> Unit,
) = TextButton(
    onClick,
    // Material makes a button at least 58 dp wide and centres a shorter word in it, out of line with what is above.
    modifier = Modifier.defaultMinSize(minWidth = 1.dp),
    contentPadding = PaddingValues(vertical = Spacing.s),
) { Text(text) }
