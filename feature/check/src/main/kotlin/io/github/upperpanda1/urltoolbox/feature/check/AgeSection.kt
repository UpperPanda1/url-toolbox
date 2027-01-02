package io.github.upperpanda1.urltoolbox.feature.check

import android.text.format.DateFormat
import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.url.finding
import io.github.upperpanda1.urltoolbox.core.url.isYoung
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.util.Date

/** When the site was registered, asked at its register after a tap (ui-build-plan.md §16). */
@Composable
internal fun AgeSection(
    age: SiteAge,
    onEvent: (CheckEvent) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    FoldCard(stringResource(R.string.check_age_title), expanded, onToggle = { expanded = !expanded }) {
        Column(
            Modifier.padding(end = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) { Age(age, onEvent) }
    }
}

@Composable
private fun Age(
    age: SiteAge,
    onEvent: (CheckEvent) -> Unit,
) {
    val answer = age.answer
    when {
        age.asking -> {
            StateLine(stringResource(R.string.check_age_asking, age.host))
            PixelButton(onClick = { onEvent(CheckEvent.AgeCancelled) }) {
                Text(stringResource(R.string.check_scan_cancel))
            }
        }
        answer == null -> {
            ScanLine(stringResource(R.string.check_age_what))
            Small(stringResource(R.string.check_age_learns, age.host, age.site.substringAfterLast('.'), age.site))
            LookUpKey(age, onEvent)
        }
        answer is AgeAnswer.Registered -> {
            StateLine(answer.inWords())
            // For a new site the reasons of the verdict say what it means.
            if (answer.finding(age.site) == null) {
                Small(stringResource(if (answer.isYoung) R.string.check_age_young else R.string.check_age_old))
            }
        }
        answer == AgeAnswer.NotFound -> StateLine(stringResource(R.string.check_age_not_found, age.site))
        answer == AgeAnswer.NoDate -> StateLine(stringResource(R.string.check_age_no_date, age.site))
        else -> {
            NoteRow(
                stringResource(answer.whatWentWrong(), age.host),
                text = null,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            LookUpKey(age, onEvent)
        }
    }
}

@Composable
private fun LookUpKey(
    age: SiteAge,
    onEvent: (CheckEvent) -> Unit,
) {
    val spoken = stringResource(R.string.check_age_look_up_spoken, age.host)
    PixelButton(
        onClick = { onEvent(CheckEvent.AgeRequested(age.site)) },
        modifier = Modifier.semantics { contentDescription = spoken },
        style = PixelButtonStyle.Tonal,
    ) { Text(stringResource(R.string.check_age_look_up)) }
}

private fun AgeAnswer.whatWentWrong(): Int =
    when (this) {
        AgeAnswer.Refused -> R.string.check_age_refused
        is AgeAnswer.Unreachable -> if (timedOut) R.string.check_age_timed_out else R.string.check_age_unreachable
        else -> R.string.check_age_down
    }

/** "Registered 6 days ago, on December 27, 2026." In days up to two months, in months up to two years. */
@Composable
private fun AgeAnswer.Registered.inWords(): String {
    val period = Period.between(on, on.plusDays(daysAgo))
    val date = on.inWords()
    return when {
        daysAgo == 0L -> stringResource(R.string.check_age_today, date)
        daysAgo == 1L -> stringResource(R.string.check_age_yesterday, date)
        period.toTotalMonths() < 2 -> ago(R.plurals.check_age_days, daysAgo.toInt(), date)
        period.years < 2 -> ago(R.plurals.check_age_months, period.toTotalMonths().toInt(), date)
        else -> ago(R.plurals.check_age_years, period.years, date)
    }
}

@Composable
private fun ago(
    @PluralsRes words: Int,
    count: Int,
    date: String,
): String = pluralStringResource(words, count, count, date)

@Composable
private fun LocalDate.inWords(): String =
    DateFormat
        .getLongDateFormat(LocalContext.current)
        .format(Date.from(atStartOfDay(ZoneId.systemDefault()).toInstant()))
