package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import io.github.upperpanda1.urltoolbox.core.designsystem.theme.Spacing
import io.github.upperpanda1.urltoolbox.core.ui.AppDialog
import io.github.upperpanda1.urltoolbox.core.ui.CheckRow
import io.github.upperpanda1.urltoolbox.feature.library.R

/** Ticks tags for one item or several. Enter or a comma turns what was typed into a ticked row. */
@Composable
internal fun TagsDialog(
    start: TagsDraft,
    onDone: (add: List<String>, remove: Set<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(start) }
    AppDialog(
        stringResource(R.string.organise_tags),
        stringResource(R.string.organise_done),
        onAct = { onDone(draft.add, draft.remove) },
        onDismiss,
    ) {
        OutlinedTextField(
            draft.typed,
            onValueChange = { draft = draft.typing(it.take(MAX_TYPED)) },
            modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.s),
            label = { Text(stringResource(R.string.organise_add_tag)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            // Doesn't close the keyboard: another tag may follow.
            keyboardActions = KeyboardActions(onDone = { draft = draft.entered() }),
        )
        draft.choices.forEach { tag -> CheckRow(tag.name, tag.now) { draft = draft.toggled(tag.name) } }
    }
}

/** So that turning the phone doesn't lose the ticks. */
private val DraftSaver: Saver<TagsDraft, Any> =
    listSaver(
        save = { draft ->
            listOf<Any>(draft.typed) + draft.choices.flatMap { listOf(it.id ?: NEW, it.name, it.was.name, it.now.name) }
        },
        restore = { saved ->
            val choices =
                saved.drop(1).chunked(FIELDS) { fields ->
                    val (was, now) = fields.takeLast(2).map { ToggleableState.valueOf(it as String) }
                    TagChoice((fields[0] as Long).takeIf { it != NEW }, fields[1] as String, was, now)
                }
            TagsDraft(choices, saved.first() as String)
        },
    )

private const val NEW = -1L
private const val FIELDS = 4
