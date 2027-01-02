package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.data.transfer.ImportSummary
import io.github.upperpanda1.urltoolbox.core.data.transfer.LibraryContents
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.AppDialog
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun ExportQuestion(
    contents: LibraryContents,
    onDismiss: () -> Unit,
    onAct: () -> Unit,
) = AppDialog(
    stringResource(R.string.transfer_export_title),
    stringResource(R.string.transfer_choose_place),
    onAct,
    onDismiss,
) {
    val (items, passwords, loginKeys) = contents
    val secrets =
        listOf(R.plurals.transfer_passwords to passwords, R.plurals.transfer_login_keys to loginKeys)
            .filter { (_, count) -> count > 0 }
            .map { (words, count) -> pluralStringResource(words, count, count) }
    val what =
        when (secrets.size) {
            0 -> pluralStringResource(R.plurals.transfer_export_items, items, items)
            1 -> pluralStringResource(R.plurals.transfer_export_items_and_passwords, items, items, secrets.single())
            else -> {
                val both = stringResource(R.string.transfer_passwords_and_keys, secrets.first(), secrets.last())
                pluralStringResource(R.plurals.transfer_export_items_and_passwords, items, items, both)
            }
        }
    Sentences(listOf(what, stringResource(R.string.transfer_export_keys)))
}

@Composable
internal fun ImportQuestion(
    file: ImportSummary,
    onDismiss: () -> Unit,
    onAct: () -> Unit,
) = AppDialog(
    stringResource(R.string.transfer_import_title),
    stringResource(R.string.transfer_import),
    onAct,
    onDismiss,
) {
    val comesIn =
        listOfNotNull(
            file.added.sentence(R.plurals.transfer_new),
            file.completed.sentence(R.plurals.transfer_completed),
            file.names.sentence(R.plurals.transfer_names),
        ).joinToString(" ")
    Sentences(listOf(file.origin(), comesIn) + file.leftOut() + stringResource(R.string.transfer_own_files))
}

@Composable
private fun ImportSummary.origin(): String {
    val day = exported?.atZone(ZoneId.systemDefault())?.toLocalDate()
    return if (day == null) {
        pluralStringResource(R.plurals.transfer_file, total, total)
    } else {
        val date = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
        pluralStringResource(R.plurals.transfer_file_from, total, total, date)
    }
}

@Composable
internal fun ImportSummary.leftOut(): List<String> =
    listOfNotNull(
        expired.sentence(R.plurals.transfer_expired, keptDays ?: 0),
        unreadable.sentence(R.plurals.transfer_unreadable),
    )

/** Null for none: a sentence that says nothing is left out. */
@Composable
private fun Int.sentence(
    @PluralsRes text: Int,
    vararg more: Any,
): String? = if (this == 0) null else pluralStringResource(text, this, this, *more)

@Composable
private fun Sentences(sentences: List<String>) =
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) { sentences.forEach { Text(it) } }
