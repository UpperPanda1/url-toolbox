package io.github.upperpanda1.urltoolbox.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.upperpanda1.urltoolbox.core.datastore.ApiKeyStore
import io.github.upperpanda1.urltoolbox.core.datastore.StoredKey
import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class KeyState { None, Saved, Unreadable }

/** The dialog on show. It is never in the saved state, because [Add] holds a key. */
sealed interface KeysDialog {
    val owner: KeyOwner

    /** @property failed the phone couldn't do it, last time. */
    val failed: Boolean

    class Add(
        override val owner: KeyOwner,
        val typed: String = "",
        override val failed: Boolean = false,
    ) : KeysDialog {
        /** What Save would keep; null while there is nothing to save. */
        val key: ApiKey? = ApiKey.of(typed)

        /** Long enough to be one, and still none. Before that, someone may just be typing. */
        val isWrong: Boolean get() = key == null && typed.trim().length >= LONG_ENOUGH
    }

    data class Remove(
        override val owner: KeyOwner,
        override val failed: Boolean = false,
    ) : KeysDialog

    private companion object {
        const val LONG_ENOUGH = 8
    }
}

class KeysUiState(
    val keys: Map<KeyOwner, KeyState>,
    val dialog: KeysDialog? = null,
)

sealed interface KeysEvent {
    /** Add or replace. */
    data class AddTapped(
        val owner: KeyOwner,
    ) : KeysEvent

    data class RemoveTapped(
        val owner: KeyOwner,
    ) : KeysEvent

    /** Not a data class: its text would be the key. */
    class Typed(
        val text: String,
    ) : KeysEvent

    data object Confirmed : KeysEvent

    data object Dismissed : KeysEvent
}

/** The person's own keys (ui-build-plan.md §10.4). Nothing here contacts anyone, and a saved key is never shown again. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class KeysViewModel
    @Inject
    constructor(
        private val keys: ApiKeyStore,
    ) : ViewModel() {
        private val dialog = MutableStateFlow<KeysDialog?>(null)

        /** Null until the keys are looked at, so no card asks for one that is there. */
        val uiState: StateFlow<KeysUiState?> =
            combine(
                keys.saved.mapLatest { saved -> KeyOwner.entries.associateWith { stateOf(it, saved) } },
                dialog,
                ::KeysUiState,
            ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

        /** Opening it is the only way to know that it still can be. */
        private suspend fun stateOf(
            owner: KeyOwner,
            saved: Set<KeyOwner>,
        ): KeyState =
            when {
                owner !in saved -> KeyState.None
                keys.read(owner) is StoredKey.Readable -> KeyState.Saved
                else -> KeyState.Unreadable
            }

        fun onEvent(event: KeysEvent) {
            when (event) {
                is KeysEvent.AddTapped -> dialog.value = KeysDialog.Add(event.owner)
                is KeysEvent.RemoveTapped -> dialog.value = KeysDialog.Remove(event.owner)
                is KeysEvent.Typed ->
                    dialog.update {
                        (it as? KeysDialog.Add)?.let { add -> KeysDialog.Add(add.owner, event.text.take(MAX_TYPED)) }
                            ?: it
                    }
                KeysEvent.Confirmed -> viewModelScope.launch { confirm() }
                KeysEvent.Dismissed -> dialog.value = null
            }
        }

        /** The dialog closes when it worked, and otherwise says so with everything still in it. */
        private suspend fun confirm() {
            val asked = dialog.value ?: return
            val after =
                when (asked) {
                    is KeysDialog.Add -> {
                        val key = asked.key ?: return
                        if (keys.save(
                                asked.owner,
                                key,
                            )
                        ) {
                            null
                        } else {
                            KeysDialog.Add(asked.owner, asked.typed, failed = true)
                        }
                    }
                    is KeysDialog.Remove -> if (keys.remove(asked.owner)) null else asked.copy(failed = true)
                }
            dialog.compareAndSet(asked, after)
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L

            /** More than any key has, so that one that is too long is seen as such. */
            const val MAX_TYPED = 1_000
        }
    }
