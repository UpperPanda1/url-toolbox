package io.github.upperpanda1.urltoolbox.core.data.transfer

import io.github.upperpanda1.urltoolbox.core.data.cleanName
import io.github.upperpanda1.urltoolbox.core.data.nameKey
import io.github.upperpanda1.urltoolbox.core.data.styleJsonOf
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.database.OrganisedItem
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import java.time.DateTimeException
import java.time.Instant

/*
 * The rules of an import (data-model.md §6), without the database: which entries of a file make sense, and how two
 * items with the same text become one. A file is only ever a claim, so everything in it has limits.
 */

/** Far above what any code or link the app saves has, and far below the 2 MB that Android hands over of one row. */
private const val MAX_TEXT = 20_000
private const val MAX_SCANS = 1_000_000

/** A folder is in one other at most (Q3). */
private const val MAX_DEPTH = 2

/**
 * An entry of a file that makes sense.
 *
 * @property item as the library stores it, but for the folder and what the app works out itself, unless [isWorkedOut].
 * @property folder its name, after the name of the folder it is in, if any. Null for no folder.
 * @property tags each once.
 */
internal data class Entry(
    val item: LibraryItemEntity,
    val folder: List<String>?,
    val tags: List<String>,
    val isWorkedOut: Boolean = false,
)

/** What makes two items the same, as everywhere in the app. */
internal val LibraryItemEntity.identity get() = kind to content

/** What there is to import. */
internal class Contents(
    val folders: List<List<String>>,
    val tags: List<String>,
    val entries: List<Entry>,
)

/** Null when it makes no sense. Whether the links of a short link are links isn't checked here. */
internal fun FileItem.toEntry(now: Instant): Entry? {
    val kind = named<ItemKind>(kind)
    val text = content?.takeIf { it.length in 1..MAX_TEXT }
    val created = created?.toInstantOrNull()?.coerceIn(Instant.EPOCH, now)
    val goesTo = longUrl?.takeIf { kind == ItemKind.SHORT_LINK && it.length in 1..MAX_TEXT }
    if (kind == null || text == null || created == null || (kind == ItemKind.SHORT_LINK && goesTo == null)) return null
    val last = (last?.toInstantOrNull() ?: created).coerceIn(created, now)
    val item =
        LibraryItemEntity(
            kind = kind.name,
            title = name?.let(::cleanName)?.ifEmpty { null },
            content = text,
            contentType = (if (kind == ItemKind.SHORT_LINK) ContentType.URL else ContentType.TEXT).name,
            colorLabel = named<LabelColor>(color)?.name,
            source = (named<ItemSource>(source) ?: ItemSource.MANUAL).name,
            scanCount = scans.coerceIn(1, MAX_SCANS),
            createdAt = created.toEpochMilli(),
            updatedAt = last.toEpochMilli(),
        )
    return Entry(
        when (kind) {
            ItemKind.SCAN -> item.copy(format = named<BarcodeFormat>(format)?.name)
            ItemKind.GENERATED ->
                item.copy(
                    format = BarcodeFormat.QR_CODE.name,
                    styleJson = styleJsonOf(named<QrLook>(look) ?: QrLook.CLASSIC),
                )
            ItemKind.SHORT_LINK ->
                item.copy(
                    provider = named<ShortenerId>(service)?.name,
                    longUrl = goesTo,
                    // As the app does it: the search index covers this column and not `longUrl`.
                    finalUrl = goesTo,
                    alias = ending?.take(MAX_TEXT)?.ifEmpty { null },
                )
        },
        folder?.toPath(),
        tags.toNames(),
    )
}

/** Null for a name this version doesn't know. */
private inline fun <reified E : Enum<E>> named(name: String?): E? = enumValues<E>().firstOrNull { it.name == name }

internal fun String.toInstantOrNull(): Instant? =
    try {
        Instant.parse(this)
    } catch (_: DateTimeException) {
        null
    }

/** By the app's rules for names. Null when no name is left. */
internal fun List<String>.toPath(): List<String>? =
    take(MAX_DEPTH).map(::cleanName).filter { it.isNotEmpty() }.ifEmpty { null }

internal fun List<String>.toNames(): List<String> = map(::cleanName).filter { it.isNotEmpty() }.distinctBy(::nameKey)

/** Entries with the same text become one; the first one's name, colour and folder count. */
internal fun List<Entry>.joined(): List<Entry> =
    groupBy { it.item.identity }.values.map { same ->
        same.reduce { first, next ->
            first.copy(
                item = first.item.completedWith(next.item),
                folder = first.folder ?: next.folder,
                tags = (first.tags + next.tags).distinctBy(::nameKey),
            )
        }
    }

/**
 * What is here, with what [other] has and it lacks. The counts aren't added up, or the same file twice would count
 * twice.
 */
internal fun LibraryItemEntity.completedWith(other: LibraryItemEntity): LibraryItemEntity =
    copy(
        title = title ?: other.title,
        colorLabel = colorLabel ?: other.colorLabel,
        folderId = folderId ?: other.folderId,
        scanCount = maxOf(scanCount, other.scanCount),
        createdAt = minOf(createdAt, other.createdAt),
        updatedAt = maxOf(updatedAt, other.updatedAt),
    )

/** What an import would do now. */
internal class Plan(
    val added: List<Entry>,
    val known: List<Known>,
    val expired: Int,
) {
    val completed: Int = known.count { it.isCompleted }
}

/** An entry that is here already, with the tags it has and the item here lacks. */
internal data class Known(
    val here: OrganisedItem,
    val entry: Entry,
    val newTags: List<String>,
) {
    /** Whether the person would see a difference. A higher count alone isn't worth a word. */
    val isCompleted: Boolean =
        newTags.isNotEmpty() ||
            (here.item.title == null && entry.item.title != null) ||
            (here.item.colorLabel == null && entry.item.colorLabel != null) ||
            (here.item.folderId == null && entry.folder != null)
}

private fun Entry.knownAs(here: OrganisedItem): Known {
    val tagsHere = here.tags.map { nameKey(it.name) }.toSet()
    return Known(here, this, tags.filter { nameKey(it) !in tagsHere })
}

/** @param cutoff scans last seen before it are deleted at the app's next start, unless the person kept them. */
internal fun List<Entry>.plannedFor(
    library: List<OrganisedItem>,
    cutoff: Long?,
): Plan {
    val here = library.associateBy { it.item.identity }
    val (known, unknown) = partition { it.item.identity in here }
    val (expired, added) = unknown.partition { cutoff != null && it.isScanBefore(cutoff) && !it.isKept() }
    return Plan(added, known.map { it.knownAs(here.getValue(it.item.identity)) }, expired.size)
}

private fun Entry.isScanBefore(cutoff: Long) = item.kind == ItemKind.SCAN.name && item.updatedAt < cutoff

/** As the library counts it, whose favourites and notes no file has. */
private fun Entry.isKept() = item.title != null || item.colorLabel != null || folder != null || tags.isNotEmpty()
