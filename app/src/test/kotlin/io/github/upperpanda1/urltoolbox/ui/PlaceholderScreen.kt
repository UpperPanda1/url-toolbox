package io.github.upperpanda1.urltoolbox.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.ScreenBar

/** Stands in for a real screen in the shell's tests: its title bar and one line. */
@Composable
fun PlaceholderScreen(
    @StringRes title: Int,
    testTag: String,
    onOpenSettings: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    Scaffold(
        modifier = Modifier.testTag(testTag),
        topBar = { ScreenBar(stringResource(title), onOpenSettings, onBack) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).padding(Spacing.l), contentAlignment = Alignment.Center) {
            Text("Coming soon", style = MaterialTheme.typography.bodyLarge)
        }
    }
}
