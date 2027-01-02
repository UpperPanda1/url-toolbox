package io.github.upperpanda1.urltoolbox.core.ui.result

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.isSecret
import io.github.upperpanda1.urltoolbox.core.payload.onThePackage
import io.github.upperpanda1.urltoolbox.core.qr.Barcode
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.LinkActions
import io.github.upperpanda1.urltoolbox.core.ui.LinkAnswer
import io.github.upperpanda1.urltoolbox.core.ui.LinkView
import io.github.upperpanda1.urltoolbox.core.ui.MakeWords
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.QuietWords
import io.github.upperpanda1.urltoolbox.core.ui.R
import io.github.upperpanda1.urltoolbox.core.ui.Reasons
import io.github.upperpanda1.urltoolbox.core.ui.SectionTitle
import io.github.upperpanda1.urltoolbox.core.ui.TakenOutOf
import io.github.upperpanda1.urltoolbox.core.ui.ToCheck
import io.github.upperpanda1.urltoolbox.core.ui.TraceKey
import io.github.upperpanda1.urltoolbox.core.ui.canBeRemade
import io.github.upperpanda1.urltoolbox.core.ui.code.ShowBarcode
import io.github.upperpanda1.urltoolbox.core.ui.present
import io.github.upperpanda1.urltoolbox.core.ui.rememberLinkActions
import io.github.upperpanda1.urltoolbox.core.ui.rememberedAs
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
 * What the Library knows of a link that it shows again.
 *
 * @property verdict what was said about it before, which an offline check may not find again ([rememberedAs]).
 * @property putBack the tracking parts that were put back into it.
 */
class SeenBefore(
    val verdict: Verdict?,
    val putBack: Set<String> = emptySet(),
)

/**
 * A code's result, over the scanner or the Library (ui-build-plan.md §5.4).
 *
 * @param text the code exactly as scanned; [payload] keeps only what the card shows of it.
 * @param inspection the offline check, when the code is or holds a link.
 * @param barcode the same code again, to be shown to a till; null where it can't be drawn.
 * @param before what the Library knows of the link, when this isn't the first look at it.
 * @param footer the closing line: whether it is saved, or when it was scanned.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultSheet(
    text: String,
    payload: Payload,
    inspection: UrlInspection?,
    barcode: Barcode?,
    navigation: ResultNavigation,
    onDismiss: () -> Unit,
    before: SeenBefore? = null,
    footer: @Composable () -> Unit,
) = CodeSheet(onDismiss) { snackbar ->
    ResultContent(text, payload, inspection, barcode, rememberResultActions(navigation, snackbar), before, footer)
}

/** Material's sheet, opened whole so that the answer is never half hidden, with room for messages inside it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeSheet(
    onDismiss: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable (SnackbarHostState) -> Unit,
) {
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
    barcode: Barcode?,
    actions: ResultActions,
    before: SeenBefore? = null,
    footer: @Composable () -> Unit,
) {
    // `tg://…`: the parser takes only web links for links, but this is all there is. Not `1.2.3.4` or `backup.zip`:
    // they may be no links at all, and what was scanned would be copied with an "https://" that nobody wrote.
    val onlyALink =
        payload is Payload.Text && inspection?.assumedScheme == false && inspection.matchedText == payload.text.trim()
    val source =
        when (payload) {
            is Payload.Link -> ToCheck(payload.url, oneLink = true, putBack = before?.putBack.orEmpty())
            is Payload.Text -> ToCheck(payload.text.trim(), oneLink = onlyALink)
            else -> null
        }?.takeIf { inspection?.url != null }
    // Once, with the first words there are.
    val showBarcode: @Composable () -> Unit = {
        barcode?.takeUnless { payload.isSecret }?.let { ShowBarcode(it, payload, inspection?.registrableDomain) }
    }
    val view = payloadView(payload)?.takeUnless { onlyALink }
    SheetColumn {
        view?.let {
            val look = payload.type.look()
            PayloadCard(
                look.copy(name = view.name ?: look.name),
                view.rows,
                Modifier.testTag("result_card"),
                view.note,
            )
            view.warning?.let { Warning(it) }
            Column {
                PayloadButtons(view, payload.mainAction(), actions, sayText = source?.oneLink == false)
                QuietWords {
                    showBarcode()
                    payload.search(inspection)?.let {
                        QuietAction(stringResource(R.string.result_search_web)) { actions.launch(it) }
                    }
                    if (payload.canBeRemade(inspection)) {
                        QuietAction(stringResource(R.string.link_make_code)) { actions.makeCode(text) }
                    }
                }
            }
        }
        if (inspection != null && source != null) {
            if (!source.oneLink) SectionTitle(stringResource(R.string.result_link_inside))
            LinkPart(present(inspection).rememberedAs(before?.verdict), source, actions) {
                if (view == null) showBarcode()
            }
        }
        footer()
    }
}

/** @param source the code's whole text, so that Check finds the same links in it. */
@Composable
private fun LinkPart(
    view: LinkView,
    source: ToCheck,
    actions: ResultActions,
    firstWord: @Composable () -> Unit,
) {
    LinkAnswer(view, actions.link, Modifier.testTag("result_link_card"))
    Reasons(view.reasons)
    TakenOutOf(view)
    OnThePackage(source.text)
    Column {
        view.traceHost?.let { host ->
            TraceKey(host) { actions.check(source.copy(trace = true)) }
        }
        // A link inside a text has its QR code offered above, for the whole text.
        MakeWords(view, actions.shorten, actions.makeCode.takeIf { source.oneLink }) {
            firstWord()
            QuietAction(stringResource(R.string.result_see_in_check)) { actions.check(source) }
        }
    }
}

/** What using the code would do, above the keys that do it. */
@Composable
private fun Warning(warning: PayloadWarning) =
    NoteRow(
        stringResource(warning.title),
        stringResource(warning.text, warning.arg),
        glyph = PixelIcons.VerdictDanger,
        weight = stringResource(R.string.link_weight_danger),
    )

/** A link that is printed on a package says what bars and dates would: tills read the same code. */
@Composable
private fun OnThePackage(link: String) {
    val product = remember(link) { Payload.Link(link).onThePackage() } ?: return
    val view = remember(product) { payloadView(product) } ?: return
    var expanded by rememberSaveable { mutableStateOf(true) }
    FoldCard(stringResource(R.string.result_on_the_package), expanded, onToggle = { expanded = !expanded }) {
        Column(
            Modifier.padding(end = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            PayloadRows(view.rows)
            view.note?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
        }
    }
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
