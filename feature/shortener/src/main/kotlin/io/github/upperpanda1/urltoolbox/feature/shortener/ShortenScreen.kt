package io.github.upperpanda1.urltoolbox.feature.shortener

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.data.ShortenResult
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.ui.CleanedCard
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.LinkInput
import io.github.upperpanda1.urltoolbox.core.ui.LinkWarning
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.ScreenBar
import io.github.upperpanda1.urltoolbox.core.ui.ScreenColumn
import io.github.upperpanda1.urltoolbox.core.ui.ShortenBlock
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultFooter
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.ui.result.ShortLinkAnswer
import io.github.upperpanda1.urltoolbox.core.ui.R as UiR

/**
 * The Make tab's short links, wired to their ViewModel.
 *
 * @param header the words that switch between the halves, above everything else in the column.
 */
@Composable
fun ShortenRoute(
    onOpenSettings: () -> Unit,
    onOpenKeys: () -> Unit,
    navigation: ResultNavigation,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ShortenViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ShortenScreen(state, viewModel::onEvent, onOpenSettings, onOpenKeys, navigation, header, modifier)
}

/** Turns a long link into a short one (ui-build-plan.md §6). */
@Composable
fun ShortenScreen(
    state: ShortenUiState,
    onEvent: (ShortenEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenKeys: () -> Unit,
    navigation: ResultNavigation,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val actions = rememberLinkActions(navigation.openLink, snackbar)
    Scaffold(
        modifier = modifier.testTag("screen_Make"),
        topBar = { ScreenBar(stringResource(R.string.shorten_title), onOpenSettings = onOpenSettings) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        ScreenColumn(padding) {
            header()
            val link = state.link
            key(state.handOvers) {
                LinkInput(
                    state.input,
                    // What will be sent, not what was pasted.
                    folded = (link as? LinkToShorten.Found)?.link,
                    stringResource(R.string.shorten_field_label),
                    stringResource(R.string.shorten_field_placeholder),
                    onChange = { onEvent(ShortenEvent.InputChanged(it)) },
                )
            }
            when (link) {
                LinkToShorten.Nothing ->
                    LinkyMessage(
                        stringResource(R.string.shorten_empty_title),
                        stringResource(R.string.shorten_empty_hint),
                    )
                LinkToShorten.NoLink ->
                    Text(stringResource(R.string.shorten_no_link), style = MaterialTheme.typography.bodyLarge)
                is LinkToShorten.Found -> Found(link, state, onEvent, actions, navigation, onOpenKeys)
            }
        }
    }
    state.noteFor?.let { Note(it, state.withKey, onEvent) }
}

@Composable
private fun Found(
    link: LinkToShorten.Found,
    state: ShortenUiState,
    onEvent: (ShortenEvent) -> Unit,
    actions: LinkActions,
    navigation: ResultNavigation,
    onOpenKeys: () -> Unit,
) {
    val step = state.step
    when {
        step is ShortenStep.Done -> Done(step, link, onEvent, actions, navigation.makeCode)
        link.block != null -> Blocked(link, link.block, navigation)
        else -> {
            val view = present(link.inspection)
            LinkWarning(view, link.link, Modifier.testTag("shorten_warning"))
            if (view.removed.isNotEmpty()) CleanedCard(view.removed) { onEvent(ShortenEvent.PutBack(it)) }
            ServiceCard(state.service, state.keys) { onEvent(ShortenEvent.ServiceChosen(it)) }
            state.endingRule?.let { rule ->
                EndingCard(state.service, rule, state.ending) { onEvent(ShortenEvent.EndingChanged(it)) }
            }
            val careful = view.verdict >= Verdict.CAUTION
            if (state.service.handOff) {
                HandOffPart(state.step, state.service, link.link, careful, actions, onEvent)
            } else {
                SendPart(state, link.link, careful, onEvent, onOpenKeys)
            }
        }
    }
}

/** Why this link can't be shortened; for a short one, the way to the link behind it. */
@Composable
private fun Blocked(
    link: LinkToShorten.Found,
    block: ShortenBlock,
    navigation: ResultNavigation,
) = when (block) {
    ShortenBlock.NotWeb -> NoteRow(stringResource(R.string.shorten_not_web), text = null)
    ShortenBlock.HomeNetwork ->
        NoteRow(stringResource(R.string.shorten_home), stringResource(R.string.shorten_home_text))
    ShortenBlock.AlreadyShort -> {
        NoteRow(stringResource(R.string.shorten_already_short), stringResource(R.string.shorten_already_short_text))
        val host = present(link.inspection).traceHost.orEmpty()
        PixelButton(
            onClick = { navigation.check(ToCheck(link.link, trace = true, oneLink = true)) },
            style = PixelButtonStyle.Tonal,
        ) { Text(stringResource(UiR.string.link_trace, host)) }
    }
}

@Composable
private fun Done(
    step: ShortenStep.Done,
    link: LinkToShorten.Found,
    onEvent: (ShortenEvent) -> Unit,
    actions: LinkActions,
    makeCode: (String) -> Unit,
) {
    val made = step.made
    ShortLinkAnswer(
        made.link.shortUrl,
        made.link.longUrl,
        link.inspection,
        actions,
        makeCode,
        heading = if (made.before) UiR.string.short_link else R.string.shorten_done,
    )
    Text(
        made.isPublic(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val saved = made.saved != null
    ResultFooter(stringResource(if (saved) R.string.shorten_saved else R.string.shorten_not_saved)) {
        if (!saved) {
            TextButton(onClick = { onEvent(ShortenEvent.Save) }) { Text(stringResource(R.string.shorten_save)) }
        }
        TextButton(onClick = { onEvent(ShortenEvent.Another) }) { Text(stringResource(R.string.shorten_another)) }
    }
}

/** What can still be done about a link that anyone can open, which depends on whose it is. */
@Composable
private fun ShortenResult.Made.isPublic(): String =
    when {
        before -> stringResource(R.string.shorten_done_before)
        withKey -> stringResource(R.string.shorten_done_key, link.service.host)
        link.service.handOff -> stringResource(R.string.shorten_done_website)
        else -> stringResource(R.string.shorten_done_public)
    }

/** Shown once, before anything is ever sent, as before the first trace. */
@Composable
private fun Note(
    service: ShortenerId,
    withKey: Boolean,
    onEvent: (ShortenEvent) -> Unit,
) {
    val text = if (withKey) R.string.shorten_note_text_key else R.string.shorten_note_text
    AlertDialog(
        onDismissRequest = { onEvent(ShortenEvent.NoteDismissed) },
        title = { Text(stringResource(R.string.shorten_note_title)) },
        text = { Text(stringResource(text, service.host)) },
        confirmButton = {
            TextButton(onClick = { onEvent(ShortenEvent.NoteConfirmed(service)) }) {
                Text(stringResource(R.string.shorten_note_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(ShortenEvent.NoteDismissed) }) {
                Text(stringResource(R.string.shorten_cancel))
            }
        },
    )
}
