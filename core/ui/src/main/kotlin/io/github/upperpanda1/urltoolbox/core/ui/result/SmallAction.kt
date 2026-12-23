package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/** A word to tap at the end of a line of text, without a button's height pushing the lines apart. */
@Composable
internal fun SmallAction(
    text: String,
    description: String,
    onClick: () -> Unit,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier =
            Modifier
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Spacing.s)
                .semantics { contentDescription = description },
    )
}
