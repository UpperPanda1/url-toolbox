package io.github.upperpanda1.urltoolbox.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.ui.WordTabs
import io.github.upperpanda1.urltoolbox.feature.generator.MakeCodeRoute
import io.github.upperpanda1.urltoolbox.feature.shortener.ShortenRoute
import io.github.upperpanda1.urltoolbox.navigation.MakeHalf

/**
 * QR codes and short links behind one tab (ui-build-plan.md §7.3). The half that isn't shown leaves the composition;
 * the holder keeps what was open, folded and scrolled in it, and its ViewModel keeps the rest.
 */
@Composable
fun MakeTab(
    half: MakeHalf,
    links: ShellLinks,
) {
    val words: @Composable () -> Unit = {
        WordTabs(MakeHalf.entries.map { stringResource(it.label) }, half.ordinal) {
            links.chooseHalf(MakeHalf.entries[it])
        }
    }
    rememberSaveableStateHolder().SaveableStateProvider(half) {
        when (half) {
            MakeHalf.QR_CODE -> MakeCodeRoute(links.openSettings, words)
            MakeHalf.SHORT_LINK -> ShortenRoute(links.openSettings, links.openKeys, links.result, words)
        }
    }
}
