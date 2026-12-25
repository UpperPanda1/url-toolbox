package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.ScreenSize
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/** One of several things that can be ticked, each by itself. The whole row is the check box. */
@Composable
fun CheckRow(
    title: String,
    state: ToggleableState,
    onToggle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .triStateToggleable(state, role = Role.Checkbox, onClick = onToggle)
            .heightIn(min = ScreenSize.touchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        TriStateCheckbox(state, onClick = null)
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}
