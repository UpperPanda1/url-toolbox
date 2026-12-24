package io.github.upperpanda1.urltoolbox.core.ui.result

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.LinkAnswer
import io.github.upperpanda1.urltoolbox.core.ui.LinkWarning
import io.github.upperpanda1.urltoolbox.core.ui.MakeWords
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.R
import io.github.upperpanda1.urltoolbox.core.ui.Reasons
import io.github.upperpanda1.urltoolbox.core.ui.SectionTitle
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.core.ui.canBeRemade
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCodeAnswer
import io.github.upperpanda1.urltoolbox.core.ui.picture.PictureActions
import io.github.upperpanda1.urltoolbox.core.ui.picture.rememberPictureActions
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions
import kotlinx.coroutines.launch

/** What a result can hand to the rest of the app. */
class ResultNavigation(
    /** Opens a link in a real browser; false when there is none. */
    val openLink: (String) -> Boolean,
    /** Takes a link to the Make tab, to be shortened there exactly as it is. */
    val shorten: (String) -> Unit,
    /** Shows a text in the Check screen. */
    val check: (ToCheck) -> Unit,
    /** Takes a text to the Make tab, for a QR code that says exactly that. */
    val makeCode: (String) -> Unit,
) {
    /**
     * The same, but runs [first] before leaving for another tab: a sheet closes itself, or it would be open again on
     * the way back.
     */
    fun leavingAfter(first: () -> Unit) =
        ResultNavigation(
            openLink,
            shorten = {
                first()
                shorten(it)
            },
            check = {
                first()
                check(it)
            },
            makeCode = {
                first()
                makeCode(it)
            },
        )
}

/**
 * A code's result, over the scanner or the Library (ui-build-plan.md §5.4).
 *
 * @param text the code exactly as scanned; [payload] keeps only what the card shows of it.
 * @param inspection the offline check, when the code is or holds a link.
 * @param footer the closing line: whether it is saved, or when it was scanned.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultSheet(
    text: String,
    payload: Payload,
    inspection: UrlInspection?,
    navigation: ResultNavigation,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit,
) = CodeSheet(onDismiss) { snackbar ->
    ResultContent(text, payload, inspection, rememberResultActions(navigation, snackbar), footer)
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

/**
 * A short link the person made, from the Library (ui-build-plan.md §6.7).
 *
 * @param longUrl where it goes.
 * @param destination the offline check of [longUrl].
 */
@Composable
fun ShortLinkSheet(
    shortUrl: String,
    longUrl: String,
    destination: UrlInspection,
    navigation: ResultNavigation,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit,
) = CodeSheet(onDismiss) { snackbar ->
    SheetColumn {
        ShortLinkAnswer(
            shortUrl,
            longUrl,
            destination,
            rememberLinkActions(navigation.openLink, snackbar),
            navigation.makeCode,
        )
        footer()
    }
}

/**
 * A QR code the person made, from the Library (ui-build-plan.md §7.7).
 *
 * @param inspection the offline check of [made], when it is one link.
 */
@Composable
fun MadeCodeSheet(
    made: MadeCode,
    look: QrLook,
    inspection: UrlInspection?,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit,
) = CodeSheet(onDismiss) { snackbar ->
    SheetColumn {
        MadeCodeContent(made, look, inspection, rememberPictureActions(snackbar))
        footer()
    }
}

/** The warning first, as before a link is opened or made into a code; then the code and what it says. */
@Composable
internal fun MadeCodeContent(
    made: MadeCode,
    look: QrLook,
    inspection: UrlInspection?,
    actions: PictureActions,
) {
    if (made.payload is Payload.Link && inspection?.url != null) LinkWarning(present(inspection), made.text)
    MadeCodeAnswer(made, look, actions, captioned = true)
}

@Composable
internal fun SheetColumn(content: @Composable () -> Unit) =
    Column(
        Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) { content() }

internal class ResultActions(
    val link: LinkActions,
    val launch: (PayloadAction) -> Unit,
    val shorten: (String) -> Unit,
    val check: (ToCheck) -> Unit,
    val makeCode: (String) -> Unit,
)

@Composable
private fun rememberResultActions(
    navigation: ResultNavigation,
    snackbar: SnackbarHostState,
): ResultActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val noApp = stringResource(R.string.result_no_app)
    val networkSaved = stringResource(R.string.result_network_saved)
    // Android's Wi-Fi screen closes at once unless it was started for a result (M2b plan, F9).
    val connect =
        rememberLauncherForActivityResult(StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) scope.launch { snackbar.showSnackbar(networkSaved) }
        }
    val link = rememberLinkActions(navigation.openLink, snackbar)
    return ResultActions(
        link = link,
        launch = { action ->
            val start: (
                Intent,
            ) -> Unit = if (action is PayloadAction.Connect) connect::launch else context::startActivity
            if (!action.launch(start)) scope.launch { snackbar.showSnackbar(noApp) }
        },
        shorten = navigation.shorten,
        check = navigation.check,
        makeCode = navigation.makeCode,
    )
}

@Composable
internal fun ResultContent(
    text: String,
    payload: Payload,
    inspection: UrlInspection?,
    actions: ResultActions,
    footer: @Composable () -> Unit,
) {
    SheetColumn {
        payloadView(payload)?.let { view ->
            PayloadCard(payload.type.look(), view.rows, Modifier.testTag("result_card"), view.note)
            Column {
                PayloadButtons(view, payload.mainAction(), actions)
                if (payload.canBeRemade(inspection)) {
                    QuietAction(stringResource(R.string.link_make_code)) { actions.makeCode(text) }
                }
            }
        }
        val source =
            when (payload) {
                is Payload.Link -> ToCheck(payload.url, oneLink = true)
                is Payload.Text -> ToCheck(payload.text)
                else -> null
            }
        if (inspection?.url != null && source != null) {
            if (!source.oneLink) SectionTitle(stringResource(R.string.result_link_inside))
            LinkPart(inspection, source, actions)
        }
        footer()
    }
}

/** @param source the code's whole text, so that Check finds the same links in it. */
@Composable
private fun LinkPart(
    inspection: UrlInspection,
    source: ToCheck,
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
            PixelButton(onClick = { actions.check(source.copy(trace = true)) }, style = PixelButtonStyle.Tonal) {
                Text(stringResource(R.string.link_trace, host))
            }
        }
        // A link inside a text has its QR code offered above, for the whole text.
        MakeWords(view, actions.shorten, actions.makeCode.takeIf { source.oneLink }) {
            QuietAction(stringResource(R.string.result_see_in_check)) { actions.check(source) }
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
