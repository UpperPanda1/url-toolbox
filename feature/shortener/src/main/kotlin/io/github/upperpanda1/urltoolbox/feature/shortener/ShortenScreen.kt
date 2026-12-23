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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.ui.CleanedCard
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.LinkInput
import io.github.upperpanda1.urltoolbox.core.ui.LinkyMessage
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.Reasons
import io.github.upperpanda1.urltoolbox.core.ui.ScreenBar
import io.github.upperpanda1.urltoolbox.core.ui.ScreenColumn
import io.github.upperpanda1.urltoolbox.core.ui.ShortenBlock
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.core.ui.VerdictCard
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultFooter
import io.github.upperpanda1.urltoolbox.core.ui.result.ResultNavigation
import io.github.upperpanda1.urltoolbox.core.ui.result.ShortLinkAnswer
import io.github.upperpanda1.urltoolbox.core.ui.R as UiR

/** The Make tab, wired to its ViewModel. The QR maker joins it in M4 (ui-build-plan.md §6.8). */
@Composable
fun ShortenRoute(
    onOpenSettings: () -> Unit,
    navigation: ResultNavigation,
    modifier: Modifier = Modifier,
    viewModel: ShortenViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ShortenScreen(state, viewModel::onEvent, onOpenSettings, navigation, modifier)
}

/** Turns a long link into a short one (ui-build-plan.md §6). */
@Composable
fun ShortenScreen(
    state: ShortenUiState,
    onEvent: (ShortenEvent) -> Unit,
    onOpenSettings: () -> Unit,
    navigation: ResultNavigation,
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
            val link = state.link
            LinkInput(
                state.input,
                // What will be sent, not what was pasted.
                folded = (link as? LinkToShorten.Found)?.link,
                stringResource(R.string.shorten_field_label),
                stringResource(R.string.shorten_field_placeholder),
                onChange = { onEvent(ShortenEvent.InputChanged(it)) },
            )
            when (link) {
                LinkToShorten.Nothing ->
                    LinkyMessage(
                        stringResource(R.string.shorten_empty_title),
                        stringResource(R.string.shorten_empty_hint),
                    )
                LinkToShorten.NoLink ->
                    Text(stringResource(R.string.shorten_no_link), style = MaterialTheme.typography.bodyLarge)
                is LinkToShorten.Found -> Found(link, state, onEvent, actions, navigation)
            }
        }
    }
    state.noteFor?.let { Note(it, onEvent) }
}

@Composable
private fun Found(
    link: LinkToShorten.Found,
    state: ShortenUiState,
    onEvent: (ShortenEvent) -> Unit,
    actions: LinkActions,
    navigation: ResultNavigation,
) {
    val step = state.step
    when {
        step is ShortenStep.Done -> Done(step, link, onEvent, actions)
        link.block != null -> Blocked(link, link.block, navigation)
        else -> {
            val view = present(link.inspection)
            // Otherwise the card would only repeat the line above it.
            if (view.verdict >= Verdict.CAUTION) {
                VerdictCard(view.verdict, link.link, view.cardDomain, Modifier.testTag("shorten_warning"))
                Reasons(view.reasons)
            }
            if (view.removed.isNotEmpty()) CleanedCard(view.removed) { onEvent(ShortenEvent.PutBack(it)) }
            ServiceCard(state.service) { onEvent(ShortenEvent.ServiceChosen(it)) }
            state.service.ending?.let { rule ->
                EndingCard(state.service, rule, state.ending) { onEvent(ShortenEvent.EndingChanged(it)) }
            }
            SendPart(state, link.link, careful = view.verdict >= Verdict.CAUTION, onEvent)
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
) {
    val made = step.made
    ShortLinkAnswer(
        made.link.shortUrl,
        made.link.longUrl,
        link.inspection,
        actions,
        heading = if (made.before) UiR.string.short_link else R.string.shorten_done,
    )
    Text(
        stringResource(if (made.before) R.string.shorten_done_before else R.string.shorten_done_public),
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

/** Shown once, before anything is ever sent, as before the first trace. */
@Composable
private fun Note(
    service: ShortenerId,
    onEvent: (ShortenEvent) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onEvent(ShortenEvent.NoteDismissed) },
        title = { Text(stringResource(R.string.shorten_note_title)) },
        text = { Text(stringResource(R.string.shorten_note_text, service.host)) },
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
