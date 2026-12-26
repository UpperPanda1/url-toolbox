package io.github.upperpanda1.urltoolbox.feature.check

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import java.time.Instant
import java.util.Date

@Composable
internal fun Resting(rest: ScanRest) {
    if (rest.today) {
        ScanNote(R.string.check_scan_day, stringResource(R.string.check_scan_day_text, rest.until.asTime()))
    } else {
        ScanNote(R.string.check_scan_minute, R.string.check_scan_minute_text)
    }
}

@Composable
internal fun ScanKey(
    @StringRes text: Int,
    onClick: () -> Unit,
) = PixelButton(onClick, style = PixelButtonStyle.Tonal) { Text(stringResource(text)) }

@Composable
internal fun ScanLine(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium)

/** Where the question stands. TalkBack says it when it changes. */
@Composable
internal fun StateLine(text: String) =
    Text(
        text,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
    )

@Composable
internal fun Small(text: String) =
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

@Composable
internal fun ScanNote(
    @StringRes title: Int,
    @StringRes text: Int,
) = ScanNote(title, stringResource(text))

@Composable
internal fun ScanNote(
    @StringRes title: Int,
    text: String? = null,
) = NoteRow(stringResource(title), text, Modifier.semantics { liveRegion = LiveRegionMode.Polite })

/** Midnight UTC in the phone's own time and clock: a whole minute everywhere, so nothing to round. */
@Composable
private fun Instant.asTime(): String = DateFormat.getTimeFormat(LocalContext.current).format(Date.from(this))
