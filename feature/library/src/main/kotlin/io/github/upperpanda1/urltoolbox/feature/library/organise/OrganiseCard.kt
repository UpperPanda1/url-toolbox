package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.ScreenSize
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.NoteRow
import io.github.upperpanda1.urltoolbox.core.ui.Swatch
import io.github.upperpanda1.urltoolbox.core.ui.look
import io.github.upperpanda1.urltoolbox.core.ui.revealHidden
import io.github.upperpanda1.urltoolbox.feature.library.R

/** Label, folder and tags of a saved item, for the end of its result, in the Library and after a scan. */
@Composable
fun OrganiseCard(
    itemId: Long,
    viewModel: OrganiseViewModel = hiltViewModel(),
) {
    LaunchedEffect(itemId) { viewModel.show(itemId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The item before this one may still be there for a moment.
    state?.takeIf { it.item.id == itemId }?.let { InThisRun(itemId) { OrganiseContent(it, viewModel::onEvent) } }
}

private enum class OpenDialog { Label, Folder, Tags }

@Composable
internal fun OrganiseContent(
    state: OrganiseState,
    onEvent: (OrganiseEvent) -> Unit,
    startExpanded: Boolean = false,
) {
    var expanded by rememberSaveable { mutableStateOf(startExpanded) }
    var dialog by rememberSaveable { mutableStateOf<OpenDialog?>(null) }
    val item = state.item
    val label = item.label()
    val folder = item.folder?.path()
    val tags = item.tags.joinToString { it.name }.ifEmpty { null }
    val goes = state.goesAfterDays?.let { pluralStringResource(R.plurals.organise_goes_after, it, it) }
    val summary = listOfNotNull(label, folder, tags).joinToString(" \u00B7 ").ifEmpty { goes }
    FoldCard(
        stringResource(R.string.organise_title),
        expanded,
        onToggle = { expanded = !expanded },
        Modifier.testTag("organise_card"),
        summary = summary?.takeIf { !expanded || it == goes }?.let(::AnnotatedString),
    ) {
        Choice(stringResource(R.string.organise_label), label, item.labelColor?.look()?.color) {
            dialog = OpenDialog.Label
        }
        Choice(stringResource(R.string.organise_folder), folder) { dialog = OpenDialog.Folder }
        Choice(stringResource(R.string.organise_tags), tags) { dialog = OpenDialog.Tags }
        if (state.failed) {
            NoteRow(
                stringResource(R.string.organise_failed),
                text = null,
                Modifier.padding(top = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    dialog?.let { Dialog(it, state, onEvent, onClose = { dialog = null }) }
}

/** What a label says: its name, or its colour's when it has none. */
@Composable
private fun SavedItem.label(): String? =
    title?.let(::revealHidden) ?: labelColor?.let { stringResource(it.look().name) }

/** One of the three, with what it is now. A tap changes it. */
@Composable
private fun Choice(
    name: String,
    value: String?,
    swatch: Color? = null,
    onChange: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.organise_change), onClick = onChange)
            .heightIn(min = ScreenSize.touchTarget)
            .padding(end = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = nameWidth()),
        )
        swatch?.let { Swatch(it) }
        Text(
            value ?: stringResource(R.string.organise_none),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Dialog(
    dialog: OpenDialog,
    state: OrganiseState,
    onEvent: (OrganiseEvent) -> Unit,
    onClose: () -> Unit,
) {
    val item = state.item

    fun finish(event: OrganiseEvent) {
        onClose()
        onEvent(event)
    }
    when (dialog) {
        OpenDialog.Label ->
            LabelDialog(
                item.title.orEmpty(),
                item.labelColor,
                onDone = { title, color -> finish(OrganiseEvent.Label(title, color)) },
                onClose,
            )
        OpenDialog.Folder ->
            FolderDialog(
                state.folders,
                setOf(item.folder?.id),
                onChoose = { finish(OrganiseEvent.Move(it)) },
                onNew = { finish(OrganiseEvent.MoveToNew(it)) },
                onClose,
            )
        OpenDialog.Tags ->
            TagsDialog(
                TagsDraft.of(state.tags, item.tags.associate { it.id to 1 }, items = 1),
                onDone = { add, remove -> finish(OrganiseEvent.ChangeTags(add, remove)) },
                onClose,
            )
    }
}

/**
 * Room for the longest of the three names, so that the values stand in line. Measured in letters: Android enlarges big
 * sizes less than small ones, so a width of its own wouldn't keep up with the text.
 */
@Composable
private fun nameWidth(): Dp =
    with(LocalDensity.current) {
        MaterialTheme.typography.bodyMedium.fontSize
            .toDp()
    } * NAME_LETTERS

private const val NAME_LETTERS = 4
