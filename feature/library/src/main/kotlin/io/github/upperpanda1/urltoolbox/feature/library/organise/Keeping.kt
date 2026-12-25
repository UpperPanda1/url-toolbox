package io.github.upperpanda1.urltoolbox.feature.library.organise

import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.SavedItem

/**
 * Whether the clean-up of old scans leaves this alone (data-model.md §5): it isn't a scan, or the person has done
 * something with it. The rule itself is in `LibraryItemDao.deleteUnkept`.
 */
internal val SavedItem.isKept: Boolean
    get() = kind != ItemKind.SCAN || title != null || labelColor != null || folder != null || tags.isNotEmpty()
