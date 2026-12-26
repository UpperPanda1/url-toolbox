package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/**
 * The key that traces a link, below the name of the [host] it contacts first (PR-2). The name isn't on the key,
 * because a long one, as deceptive links have, would make it two lines high (ui-build-plan.md §6.9). TalkBack says
 * both.
 */
@Composable
fun TraceKey(
    host: String,
    onClick: () -> Unit,
) {
    val spoken = stringResource(R.string.link_trace_spoken, host)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(stringResource(R.string.link_contacts, host), style = MaterialTheme.typography.bodyMedium)
        PixelButton(onClick, Modifier.semantics { contentDescription = spoken }, PixelButtonStyle.Tonal) {
            Text(stringResource(R.string.link_trace))
        }
    }
}
