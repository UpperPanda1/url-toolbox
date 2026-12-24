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
import androidx.compose.ui.text.AnnotatedString
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.ui.FoldCard
import io.github.upperpanda1.urltoolbox.core.ui.RadioRow

/** How the code is drawn (ui-build-plan.md §7.4): folded to the chosen look, as the shortener's services are. */
@Composable
internal fun LookCard(
    chosen: QrLook,
    onChoose: (QrLook) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    FoldCard(
        stringResource(R.string.make_code_look),
        expanded,
        onToggle = { expanded = !expanded },
        summary = AnnotatedString(stringResource(chosen.title())).takeUnless { expanded },
    ) {
        Column(Modifier.selectableGroup()) {
            QrLook.entries.forEach { look ->
                RadioRow(
                    stringResource(look.title()),
                    selected = look == chosen,
                    hint = stringResource(look.hint()),
                    edge = Spacing.none,
                ) { onChoose(look) }
            }
        }
    }
}

@StringRes
private fun QrLook.title(): Int =
    when (this) {
        QrLook.CLASSIC -> R.string.make_code_classic
        QrLook.CANDY -> R.string.make_code_candy
        QrLook.TILES -> R.string.make_code_tiles
    }

@StringRes
private fun QrLook.hint(): Int =
    when (this) {
        QrLook.CLASSIC -> R.string.make_code_classic_hint
        QrLook.CANDY -> R.string.make_code_candy_hint
        QrLook.TILES -> R.string.make_code_tiles_hint
    }
