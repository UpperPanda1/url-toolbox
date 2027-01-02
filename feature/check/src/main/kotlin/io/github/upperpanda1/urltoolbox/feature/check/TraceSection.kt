package io.github.upperpanda1.urltoolbox.feature.check

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.TraceKey
import io.github.upperpanda1.urltoolbox.core.ui.UrlText
import io.github.upperpanda1.urltoolbox.core.url.oldCopiesOf
import io.github.upperpanda1.urltoolbox.core.url.trace.FailReason
import io.github.upperpanda1.urltoolbox.core.url.trace.LeftBy
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceResult
import io.github.upperpanda1.urltoolbox.core.url.trace.TraceStop

@Composable
internal fun TraceSection(
    host: String,
    trace: TraceState,
    onEvent: (CheckEvent) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    FoldCard(stringResource(R.string.check_where), expanded, onToggle = { expanded = !expanded }) {
        Column(
            Modifier.padding(end = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Trace(host, trace, onEvent)
            (trace as? TraceState.Done)
                ?.assessment
                ?.result
                ?.goneLink()
                ?.let { OldCopies(it, onOpenLink) }
        }
    }
}

@Composable
private fun Trace(
    host: String,
    trace: TraceState,
    onEvent: (CheckEvent) -> Unit,
) {
    when (trace) {
        TraceState.Idle -> TraceKey(host) { onEvent(CheckEvent.TraceRequested) }
        is TraceState.Running -> {
            Text(
                stringResource(R.string.check_contacting, trace.contacting),
                style = MaterialTheme.typography.bodyMedium,
            )
            PixelButton(onClick = { onEvent(CheckEvent.TraceCancelled) }) {
                Text(stringResource(R.string.check_trace_cancel))
            }
            Hops(
                trace.hops.map { (hop, domain) -> HopRow(hop.url, domain, hopLabel(hop.status, hop.leftBy)) },
            )
            if (trace.viaProxy) ProxyNote()
        }
        is TraceState.Done -> {
            val result = trace.assessment.result
            val rows =
                result.hops.mapIndexed { index, hop ->
                    val last = index == result.hops.lastIndex
                    val label =
                        when {
                            last && result.stop == TraceStop.Destination && trace.assessment.destination != null ->
                                stringResource(
                                    R.string.check_hop_destination,
                                )
                            else ->
                                hopLabel(
                                    hop.status,
                                    hop.leftBy,
                                    notContacted =
                                        last && result.stop is TraceStop.PrivateAddress,
                                )
                        }
                    HopRow(
                        hop.url,
                        trace.assessment.hopInspections
                            .getOrNull(index)
                            ?.registrableDomain,
                        label,
                    )
                }
            Hops(rows)
            stopMessage(result.stop, reached = trace.assessment.destination != null)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            if (trace.viaProxy) ProxyNote()
            // A trace that stopped early (offline, a slow site) can be tried again.
            if (result.stop != TraceStop.Destination ||
                trace.assessment.destination == null
            ) {
                TraceKey(host) { onEvent(CheckEvent.TraceRequested) }
            }
        }
    }
}

/** For a page that is gone. The browser opens the list of its copies; the app contacts nobody. */
@Composable
private fun OldCopies(
    link: String,
    onOpenLink: (String) -> Unit,
) {
    val copies = oldCopiesOf(link) ?: return
    Column {
        Small(stringResource(R.string.check_old_copy_learns))
        QuietAction(stringResource(R.string.check_old_copy)) { onOpenLink(copies) }
    }
}

/** The page the trace ended at, when it isn't there any more. One that is slow or out of order still is. */
private fun TraceResult.goneLink(): String? {
    val end = stop
    val answeredGone = end is TraceStop.ServerAnswered && end.status in GONE
    val noSuchName = end == TraceStop.Failed(FailReason.NAME_NOT_FOUND)
    return if (answeredGone || noSuchName) hops.lastOrNull()?.url else null
}

private data class HopRow(
    val url: String,
    val domain: String?,
    val label: String,
)

@Composable
private fun hopLabel(
    status: Int?,
    leftBy: LeftBy?,
    notContacted: Boolean = false,
): String =
    when {
        // A hop with no status was either refused by us (a private address) or never answered.
        notContacted -> stringResource(R.string.check_hop_blocked)
        status == null -> stringResource(R.string.check_hop_no_answer)
        leftBy == null -> stringResource(R.string.check_hop_answered, status)
        leftBy == LeftBy.PAGE_REDIRECT -> stringResource(R.string.check_hop_page_redirect, status)
        else -> stringResource(R.string.check_hop_redirect, status)
    }

/** The way the link takes: a small square per hop, joined by a 2 dp line. */
@Composable
private fun Hops(rows: List<HopRow>) {
    Column {
        rows.forEachIndexed { index, row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Column(
                    Modifier.width(SQUARE_SIZE).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .padding(
                                top = Spacing.xs,
                            ).size(SQUARE_SIZE)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    if (index < rows.lastIndex) {
                        Box(Modifier.width(SQUARE_LINE).weight(1f).background(MaterialTheme.colorScheme.outlineVariant))
                    }
                }
                Column(Modifier.padding(bottom = Spacing.m)) {
                    Text(row.label, style = MaterialTheme.typography.labelLarge)
                    UrlText(row.url, row.domain, collapsedLines = HOP_LINES)
                }
            }
        }
    }
}

@Composable
private fun stopMessage(
    stop: TraceStop,
    reached: Boolean,
): String? =
    when (stop) {
        // A shortener's own page: the trace got an answer, but not a destination.
        TraceStop.Destination -> if (reached) null else stringResource(R.string.check_stop_own_page)
        is TraceStop.ServerAnswered -> stringResource(R.string.check_stop_server_answered, stop.status)
        TraceStop.StoppedBySite -> stringResource(R.string.check_stop_stopped_by_site)
        TraceStop.BrokenRedirect -> stringResource(R.string.check_stop_broken)
        is TraceStop.NonWebTarget -> stringResource(R.string.check_stop_non_web)
        TraceStop.TlsProblem -> stringResource(R.string.check_stop_tls)
        is TraceStop.PrivateAddress -> stringResource(R.string.check_stop_private)
        is TraceStop.Failed ->
            stringResource(
                when (stop.reason) {
                    FailReason.NAME_NOT_FOUND -> R.string.check_stop_name_not_found
                    FailReason.TIMEOUT -> R.string.check_stop_timeout
                    FailReason.OFFLINE -> R.string.check_stop_offline
                    FailReason.OTHER -> R.string.check_stop_other
                },
            )
        TraceStop.TooManyRedirects -> stringResource(R.string.check_stop_too_many)
        TraceStop.Loop -> stringResource(R.string.check_stop_loop)
        TraceStop.NeedsCookies -> stringResource(R.string.check_stop_cookies)
        TraceStop.ScriptRedirect -> stringResource(R.string.check_stop_script)
    }

@Composable
private fun ProxyNote() {
    Text(
        stringResource(R.string.check_via_proxy),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val SQUARE_SIZE = 12.dp
private val SQUARE_LINE = 2.dp
private const val HOP_LINES = 2
private val GONE = setOf(404, 410)
