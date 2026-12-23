package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.art.Linky
import io.github.upperpanda1.urltoolbox.core.designsystem.art.LinkyPose
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/** An empty screen that says what to do next: Linky asleep, a title, a line of help and up to two [buttons]. */
@Composable
fun LinkyMessage(
    title: String,
    hint: String,
    modifier: Modifier = Modifier,
    buttons: @Composable () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(top = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Linky(LinkyPose.Sleepy, pixel = LINKY_PIXEL)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            hint,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        buttons()
    }
}

private val LINKY_PIXEL = 4.dp
