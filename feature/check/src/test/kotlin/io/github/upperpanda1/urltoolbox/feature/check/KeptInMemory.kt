package io.github.upperpanda1.urltoolbox.feature.check

import io.github.upperpanda1.urltoolbox.core.data.KeptLinkRepository
import io.github.upperpanda1.urltoolbox.core.data.SavedLink
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The Library's kept links without a database. An item's id is its place in the order they came in, from 1. */
internal class KeptInMemory : KeptLinkRepository {
    val kept = MutableStateFlow(emptyMap<String, Verdict>())
    var full = false
    var calls = 0

    /** With one, nothing is stored before it is completed. */
    var hold: CompletableDeferred<Unit>? = null

    override fun saved(link: String): Flow<SavedLink?> =
        kept
            .map { all -> all[link]?.let { SavedLink(all.keys.indexOf(link) + 1L, it) } }
            .distinctUntilChanged()

    override suspend fun keep(
        link: String,
        verdict: Verdict,
    ): SavedItem? {
        calls++
        hold?.await()
        if (full) return null
        kept.update { it + (link to verdict) }
        return SavedItem(
            id = kept.value.size.toLong(),
            kind = ItemKind.LINK,
            content = link,
            contentType = ContentType.URL,
            format = null,
            verdict = verdict,
            cleanedUrl = null,
            source = ItemSource.MANUAL,
            scanCount = 1,
            createdAt = 0,
            updatedAt = 0,
        )
    }

    override suspend fun warn(
        link: String,
        verdict: Verdict,
    ) = kept.update { all -> if (all[link]?.let { it < verdict } == true) all + (link to verdict) else all }
}
