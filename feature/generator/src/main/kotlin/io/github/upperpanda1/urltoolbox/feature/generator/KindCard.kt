package io.github.upperpanda1.urltoolbox.feature.generator

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.RadioRow
import io.github.upperpanda1.urltoolbox.core.ui.result.look

/**
 * What the code is made of (ui-build-plan.md §8.3). Folded it is one line, so that a link still has its code in sight.
 * Choosing folds it: what changes is right below.
 */
@Composable
internal fun KindCard(
    chosen: CodeKind,
    onChoose: (CodeKind) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    FoldCard(
        if (expanded) {
            stringResource(R.string.make_code_kind)
        } else {
            stringResource(R.string.make_code_kind_is, stringResource(chosen.title()))
        },
        expanded,
        onToggle = { expanded = !expanded },
    ) {
        Column(Modifier.selectableGroup()) {
            CodeKind.entries.forEach { kind ->
                RadioRow(stringResource(kind.title()), selected = kind == chosen, edge = Spacing.none) {
                    expanded = false
                    onChoose(kind)
                }
            }
        }
    }
}

@StringRes
private fun CodeKind.title(): Int = if (this == CodeKind.TEXT) R.string.make_code_field_label else type.look().name
