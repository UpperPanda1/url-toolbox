package io.github.upperpanda1.urltoolbox.core.ui.code

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButton
import io.github.upperpanda1.urltoolbox.core.designsystem.component.PixelButtonStyle
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.ui.QuietAction
import io.github.upperpanda1.urltoolbox.core.ui.R
import io.github.upperpanda1.urltoolbox.core.ui.picture.PictureActions

/**
 * A code the person made, new or from the Library (ui-build-plan.md §7.3, §7.7): the code, Share and Save picture, and
 * the quiet word that shows it full screen. Everything here is about the code on show, also while the next one is
 * being worked out: what you see is what you share.
 *
 * @param captioned say under the code what it holds, where nothing above it does.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MadeCodeAnswer(
    made: MadeCode,
    look: QrLook,
    actions: PictureActions,
    captioned: Boolean,
) {
    var fullScreen by rememberSaveable { mutableStateOf(false) }
    val caption = made.payload.caption()
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        QrSquare(made.code, look, caption, onOpen = { fullScreen = true }, Modifier.testTag("code_square"))
        if (captioned) CodeCaption(made.payload, made.registrableDomain)
    }
    Column {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            PixelButton(onClick = { actions.share(made.text, look, caption) }, style = PixelButtonStyle.Filled) {
                Text(stringResource(R.string.link_share))
            }
            PixelButton(onClick = { actions.save(made.text, look) }) {
                Text(stringResource(R.string.code_save_picture))
            }
        }
        QuietAction(stringResource(R.string.code_full_screen)) { fullScreen = true }
    }
    if (fullScreen) FullScreenCode(made, look) { fullScreen = false }
}
