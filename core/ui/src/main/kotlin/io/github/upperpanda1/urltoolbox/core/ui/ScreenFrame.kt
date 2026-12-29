package io.github.upperpanda1.urltoolbox.core.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fitInside
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.ScreenSize
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing

/**
 * A screen's title in the pixel font, with the gear on a tab and Back on a screen above one.
 *
 * @param onClose for a title that stands in for a while, as "3 selected": a cross ends that, and changes are read out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenBar(
    title: String,
    onOpenSettings: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
) {
    TopAppBar(
        title = {
            val spoken =
                Modifier.semantics {
                    heading()
                    if (onClose != null) liveRegion = LiveRegionMode.Polite
                }
            Text(title, spoken, style = MaterialTheme.typography.headlineSmall)
        },
        navigationIcon = {
            onBack?.let {
                IconButton(onClick = it) { Icon(PixelIcons.Back, stringResource(R.string.screen_back)) }
            }
            onClose?.let {
                IconButton(onClick = it) { Icon(PixelIcons.Close, stringResource(R.string.code_close)) }
            }
        },
        actions = {
            onOpenSettings?.let {
                IconButton(onClick = it) { Icon(PixelIcons.Settings, stringResource(R.string.screen_settings)) }
            }
        },
    )
}

/**
 * The scrolling column of a screen: centred and not too wide, with wider edges in a wide window. It ends where the
 * keyboard begins, so that every field of a form can be scrolled into sight.
 *
 * @param about with something else, the column begins at its top again.
 */
@Composable
fun ScreenColumn(
    padding: PaddingValues,
    about: Any? = null,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(padding).fitInside(WindowInsetsRulers.Ime.current),
        contentAlignment = Alignment.TopCenter,
    ) {
        val scroll = rememberSaveable(about, saver = ScrollState.Saver) { ScrollState(initial = 0) }
        val edge = if (maxWidth >= ScreenSize.wide) Spacing.xl else Spacing.l
        Column(
            Modifier
                .widthIn(max = ScreenSize.maxColumn)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = edge, vertical = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) { content() }
    }
}
