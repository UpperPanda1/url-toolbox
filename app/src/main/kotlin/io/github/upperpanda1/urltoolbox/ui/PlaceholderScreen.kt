package io.github.upperpanda1.urltoolbox.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.R
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/**
 * Stand-in for a screen that a later milestone builds: its title in the top bar and one line of copy.
 * Top-level screens get the Settings action; pushed screens get Back instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceholderScreen(
    @StringRes title: Int,
    testTag: String,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    Scaffold(
        modifier = modifier.testTag(testTag),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title), style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(PixelIcons.Back, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
                actions = {
                    if (onOpenSettings != null) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(PixelIcons.Settings, contentDescription = stringResource(R.string.action_settings))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(Spacing.l),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.placeholder_coming_soon), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
