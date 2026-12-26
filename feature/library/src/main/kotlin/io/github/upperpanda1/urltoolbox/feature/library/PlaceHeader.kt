package io.github.upperpanda1.urltoolbox.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.feature.library.organise.path

/** The name of the open folder or tag, and what can be done with it. */
@Composable
internal fun PlaceHeader(
    place: OpenPlace,
    actions: PlaceActions,
) = Column(Modifier.padding(top = Spacing.l)) {
    val name =
        when (place) {
            is OpenPlace.OfFolder -> place.folder.path()
            is OpenPlace.OfTag -> place.tag.name
            OpenPlace.Unsorted -> stringResource(R.string.library_unsorted)
        }
    Text(
        name,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = Spacing.l).semantics { heading() },
    )
    if (place != OpenPlace.Unsorted) {
        QuietWords {
            QuietAction(stringResource(R.string.library_rename), onClick = actions.rename)
            if ((place as? OpenPlace.OfFolder)?.folder?.parent == null && place is OpenPlace.OfFolder) {
                QuietAction(stringResource(R.string.organise_new_folder), onClick = actions.newFolder)
            }
            QuietAction(stringResource(R.string.library_delete), onClick = actions.delete)
        }
    }
}

/** A line of words to tap, as under the buttons of a result. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuietWords(content: @Composable () -> Unit) =
    FlowRow(
        Modifier.padding(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) { content() }
