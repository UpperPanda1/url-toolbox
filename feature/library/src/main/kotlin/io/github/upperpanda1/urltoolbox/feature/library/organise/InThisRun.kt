package io.github.upperpanda1.urltoolbox.feature.library.organise

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import kotlin.random.Random

/**
 * What [content] saves lasts when the phone is turned, but not when Android ended the app: which item or selection it
 * was about isn't kept then, and a dialog must not open by itself with what was typed for another.
 *
 * @param what the item or thing it is about.
 */
@Composable
internal fun InThisRun(
    what: Any,
    run: Long = THIS_RUN,
    content: @Composable () -> Unit,
) = rememberSaveableStateHolder().SaveableStateProvider("$run $what", content)

private val THIS_RUN = Random.nextLong()
