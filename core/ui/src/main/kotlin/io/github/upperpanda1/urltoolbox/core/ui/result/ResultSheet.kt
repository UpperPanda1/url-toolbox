package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.LinkAnswer
import io.github.upperpanda1.urltoolbox.core.ui.R
import io.github.upperpanda1.urltoolbox.core.ui.Reasons
import io.github.upperpanda1.urltoolbox.core.ui.SectionTitle
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions
import kotlinx.coroutines.launch

/** What a result can hand to the rest of the app. */
class ResultNavigation(
    /** Opens a link in a real browser; false when there is none. */
    val openLink: (String) -> Boolean,
    /** Shows a text in the Check screen, and starts its trace when `trace` is true. */
    val check: (text: String, trace: Boolean) -> Unit,
)

/**
 * A code's result, over the scanner or the Library (ui-build-plan.md §5.4).
 *
 * @param inspection the offline check, when the code is or holds a link.
 * @param footer the closing line: whether it is saved, or when it was scanned.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultSheet(
    payload: Payload,
    inspection: UrlInspection?,
    navigation: ResultNavigation,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit,
) = CodeSheet(onDismiss) { snackbar ->
    ResultContent(payload, inspection, rememberResultActions(navigation, snackbar), footer)
}

/** Material's sheet, opened whole so that the answer is never half hidden, with room for messages inside it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeSheet(
    onDismiss: () -> Unit,
    content: @Composable (SnackbarHostState) -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        modifier = Modifier.testTag("code_sheet"),
    ) {
        Box {
            Column(Modifier.verticalScroll(rememberScrollState())) { content(snackbar) }
            // The screen's own messages would be behind the sheet.
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

internal class ResultActions(
    val link: LinkActions,
    val launch: (PayloadAction) -> Unit,
    val check: (text: String, trace: Boolean) -> Unit,
)

@Composable
private fun rememberResultActions(
    navigation: ResultNavigation,
    snackbar: SnackbarHostState,
): ResultActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val noApp = stringResource(R.string.result_no_app)
    val link = rememberLinkActions(navigation.openLink, snackbar)
    return ResultActions(
        link = link,
        launch = { if (!it.launch(context)) scope.launch { snackbar.showSnackbar(noApp) } },
        check = navigation.check,
    )
}

@Composable
internal fun ResultContent(
    payload: Payload,
    inspection: UrlInspection?,
    actions: ResultActions,
    footer: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        payloadView(payload)?.let { view ->
            PayloadCard(payload.type.look(), view, Modifier.testTag("result_card"))
            PayloadButtons(view, payload.mainAction(), actions)
        }
        val source = (payload as? Payload.Link)?.url ?: (payload as? Payload.Text)?.text
        if (inspection?.url != null && source != null) {
            if (payload is Payload.Text) SectionTitle(stringResource(R.string.result_link_inside))
            LinkPart(inspection, source, actions)
        }
        footer()
    }
}

/** @param source the code's whole text, so that Check finds every link in it. */
@Composable
private fun LinkPart(
    inspection: UrlInspection,
    source: String,
    actions: ResultActions,
) {
    val view = present(inspection)
    LinkAnswer(view, actions.link, Modifier.testTag("result_link_card"))
    Reasons(view.reasons)
    view.unwrappedFromHost?.let {
        Text(stringResource(R.string.link_unwrapped, it), style = MaterialTheme.typography.bodyMedium)
    }
    Column {
        view.traceHost?.let { host ->
            PixelButton(onClick = { actions.check(source, true) }, style = PixelButtonStyle.Tonal) {
                Text(stringResource(R.string.link_trace, host))
            }
        }
        // No side padding, so the words line up with the buttons above.
        TextButton(onClick = { actions.check(source, false) }, contentPadding = PaddingValues(vertical = Spacing.s)) {
            Text(stringResource(R.string.result_see_in_check))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PayloadButtons(
    view: PayloadView,
    main: PayloadAction?,
    actions: ResultActions,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        main?.let {
            PixelButton(onClick = { actions.launch(it) }, style = PixelButtonStyle.Filled) {
                Text(stringResource(it.label()))
            }
        }
        val copy = view.copy
        PixelButton(
            onClick = { if (copy.secret) actions.link.copySecret(copy.text) else actions.link.copy(copy.text) },
        ) {
            Text(stringResource(copy.label))
        }
        view.share?.let { text ->
            PixelButton(onClick = { actions.link.share(text) }) { Text(stringResource(R.string.link_share)) }
        }
    }
}

@StringRes
private fun PayloadAction.label(): Int =
    when (this) {
        is PayloadAction.Connect -> R.string.result_connect
        PayloadAction.WifiSettings -> R.string.result_wifi_settings
        is PayloadAction.AddContact -> R.string.result_add_contact
        is PayloadAction.WriteEmail -> R.string.result_write_email
        is PayloadAction.Dial -> R.string.result_dial
        is PayloadAction.WriteMessage -> R.string.result_write_message
        is PayloadAction.OpenMap -> R.string.result_open_map
        is PayloadAction.AddEvent -> R.string.result_add_event
    }

/** The last line of a sheet: what happened to the code, and one thing to do about it. */
@Composable
fun ResultFooter(
    text: String,
    action: @Composable () -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        action()
    }
}
