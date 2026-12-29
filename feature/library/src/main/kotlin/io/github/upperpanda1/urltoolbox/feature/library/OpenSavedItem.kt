package io.github.upperpanda1.urltoolbox.feature.library

import io.github.upperpanda1.urltoolbox.core.data.DefaultDispatcher
import io.github.upperpanda1.urltoolbox.core.data.ReadCode
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.ui.code.MadeCode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Checks a saved item again with today's rules, without counting that as a scan. For a short link the person made, that
 * is the link it goes to: about the short link itself there is nothing to find out.
 */
class OpenSavedItem
    @Inject
    constructor(
        private val read: ReadCode,
        @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        suspend operator fun invoke(item: SavedItem): OpenItem =
            withContext(dispatcher) {
                val reading =
                    if (item.kind == ItemKind.LINK) {
                        read.kept(item.content)
                    } else {
                        read.toShow(item.longUrl ?: item.content, item.format)
                    }
                val own = item.kind == ItemKind.GENERATED
                val made = if (own) MadeCode.of(item.content, reading.payload, reading.inspection) else null
                OpenItem(item, reading, made)
            }
    }
