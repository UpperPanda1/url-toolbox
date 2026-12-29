package io.github.upperpanda1.urltoolbox.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.PixelIcons
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.RadioRow
import io.github.upperpanda1.urltoolbox.feature.library.organise.MAX_TYPED
import io.github.upperpanda1.urltoolbox.core.ui.R as UiR

/** The field keeps what is typed itself: an answer that comes late must not move the cursor. */
@Composable
internal fun SearchField(
    start: String,
    onEvent: (LibraryEvent) -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf(start) }
    val focus = LocalFocusManager.current

    fun type(text: String) {
        typed = text.take(MAX_TYPED)
        onEvent(LibraryEvent.Typed(typed))
    }
    OutlinedTextField(
        typed,
        onValueChange = ::type,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.l, vertical = Spacing.s)
                .testTag("library_search"),
        label = { Text(stringResource(R.string.library_search)) },
        trailingIcon = {
            if (typed.isNotEmpty()) {
                IconButton(onClick = { type("") }) { Icon(PixelIcons.Close, stringResource(UiR.string.input_clear)) }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    )
}

/** One line until it is opened, as in Make. Choosing folds it: what changes is right below. */
@Composable
internal fun KindCard(
    chosen: ItemKind?,
    kinds: Set<ItemKind>,
    onEvent: (LibraryEvent) -> Unit,
) = Box(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s)) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val title =
        if (expanded) {
            stringResource(R.string.library_kind)
        } else {
            stringResource(R.string.library_kind_is, stringResource(chosen.title()))
        }
    FoldCard(title, expanded, onToggle = { expanded = !expanded }) {
        Column(Modifier.selectableGroup()) {
            (listOf(null) + ItemKind.entries.filter { it in kinds }).forEach { kind ->
                RadioRow(stringResource(kind.title()), selected = kind == chosen, edge = Spacing.none) {
                    expanded = false
                    onEvent(LibraryEvent.KindChosen(kind))
                }
            }
        }
    }
}

@StringRes
private fun ItemKind?.title(): Int =
    when (this) {
        null -> R.string.library_everything
        ItemKind.SCAN -> R.string.library_scans
        ItemKind.LINK -> R.string.library_links
        ItemKind.GENERATED -> R.string.library_made_codes
        ItemKind.SHORT_LINK -> R.string.library_short_links
    }
