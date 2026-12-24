package io.github.upperpanda1.urltoolbox.feature.generator

import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode

/**
 * Everything the screen shows (ui-build-plan.md §7.5).
 *
 * @property input what the field holds; empty while the code of a handed-over text is worked out, since that text can
 *   hold a password and there is nothing yet to fold it to.
 * @property kind what the code is made of: [input], or one of the [forms].
 * @property saved the code is in the Library, in this look.
 * @property saveFailed the phone couldn't store it, and the reader hasn't been told yet.
 * @property handOvers how many texts came from results. A new one folds the field, whatever state it was left in.
 */
data class MakeCodeUiState(
    val input: String = "",
    val code: CodeOnShow = CodeOnShow.None,
    val look: QrLook = QrLook.CLASSIC,
    val saved: Boolean = false,
    val saveFailed: Boolean = false,
    val handOvers: Int = 0,
    val kind: CodeKind = CodeKind.TEXT,
    val forms: CodeForms = CodeForms(),
)

sealed interface CodeOnShow {
    data object None : CodeOnShow

    data object TooLong : CodeOnShow

    /** @property inspection the offline check, when the code is one link. */
    class Ready(
        val made: MadeCode,
        val inspection: UrlInspection?,
    ) : CodeOnShow {
        /** The squares are so small that some phones won't read it. */
        val dense: Boolean get() = made.code.size > DENSE
    }

    private companion object {
        /** Squares a side, reached from about 670 letters. */
        const val DENSE = 100
    }
}

sealed interface MakeCodeEvent {
    data class InputChanged(
        val text: String,
    ) : MakeCodeEvent

    data class KindChosen(
        val kind: CodeKind,
    ) : MakeCodeEvent

    data class FieldChanged(
        val field: FormField,
        val text: String,
    ) : MakeCodeEvent {
        /** The text can be a password. */
        override fun toString() = "FieldChanged($field)"
    }

    data class HiddenNetworkChanged(
        val hidden: Boolean,
    ) : MakeCodeEvent

    /** Restore one removed tracking part. */
    data class PutBack(
        val name: String,
    ) : MakeCodeEvent

    data class LookChosen(
        val look: QrLook,
    ) : MakeCodeEvent

    data object Save : MakeCodeEvent

    /** The reader was told that it wasn't saved. */
    data object SaveFailureShown : MakeCodeEvent

    /** Empties what is on show: the field, or this kind's form. */
    data object Another : MakeCodeEvent
}
