package io.github.upperpanda1.urltoolbox.core.data.transfer

import io.github.upperpanda1.urltoolbox.core.data.cleanName
import io.github.upperpanda1.urltoolbox.core.data.nameKey
import io.github.upperpanda1.urltoolbox.core.data.styleJsonOf
import io.github.upperpanda1.urltoolbox.core.database.LibraryItemEntity
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.model.ItemKind
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.LabelColor
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.model.ShortenerId
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import java.time.DateTimeException
import java.time.Instant

/*
 * The rules of an import (data-model.md §6), without the database: which entries of a file make sense, and how two
 * items with the same text become one. A file is only ever a claim, so everything in it has limits.
 */

/** Far above what any code or link the app saves has, and far below the 2 MB that Android hands over of one row. */
private const val MAX_TEXT = 20_000
private const val MAX_SCANS = 1_000_000L

/** Of a name, before anything is done with it. The app itself keeps 40 letters. */
private const val MAX_NAME_GIVEN = 1_000

/** Of one item. */
private const val MAX_TAGS = 1_000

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

/** Null when it makes no sense. Whether the links of a short link are links isn't checked here. */
internal fun FileItem.toEntry(now: Instant): Entry? {
    val kind = named<ItemKind>(kind) ?: return null
    val text = content.sensible() ?: return null
    val created = created?.toInstantOrNull()?.coerceIn(Instant.EPOCH, now) ?: return null
    val goesTo = if (kind == ItemKind.SHORT_LINK) longUrl.sensible() ?: return null else null
    val last = (last?.toInstantOrNull() ?: created).coerceIn(created, now)
    val item =
        LibraryItemEntity(
            kind = kind.name,
            title = name?.let(::nameOf)?.ifEmpty { null },
            content = text,
            contentType = (if (kind == ItemKind.SHORT_LINK) ContentType.URL else ContentType.TEXT).name,
            colorLabel = named<LabelColor>(color)?.name,
            source = (named<ItemSource>(source) ?: ItemSource.MANUAL).name,
            scanCount = scans.coerceIn(1, MAX_SCANS).toInt(),
            createdAt = created.toEpochMilli(),
            updatedAt = last.toEpochMilli(),
        )
    return Entry(
        when (kind) {
            ItemKind.SCAN -> item.copy(format = named<BarcodeFormat>(format)?.name)
            ItemKind.LINK -> item.copy(verdict = warning.asWarning()?.name)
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
        tags.take(MAX_TAGS).toNames(),
    )
}

/** Null for anything that would say a link is all right, or that this version doesn't know. */
internal fun String?.asWarning(): Verdict? = named<Verdict>(this)?.takeIf { it >= Verdict.CAUTION }

/** Half an emoji becomes something else in the database, and the item would be new again at every import. */
private fun String?.sensible(): String? = this?.takeIf { it.length in 1..MAX_TEXT && !it.hasHalfALetter() }

/** By the app's rules for names. */
private fun nameOf(given: String): String = cleanName(given.take(MAX_NAME_GIVEN))

/** Null for a name this version doesn't know. */
private inline fun <reified E : Enum<E>> named(name: String?): E? = enumValues<E>().firstOrNull { it.name == name }

internal fun String.toInstantOrNull(): Instant? =
    try {
        Instant.parse(this)
    } catch (_: DateTimeException) {
        null
    }

/** Null when no name is left. */
internal fun List<String>.toPath(): List<String>? =
    take(MAX_DEPTH).map(::nameOf).filter { it.isNotEmpty() }.ifEmpty { null }

internal fun List<String>.toNames(): List<String> = map(::nameOf).filter { it.isNotEmpty() }.distinctBy(::nameKey)

/** Entries with the same text become one; the first one's name, colour and folder count. */
internal fun List<Entry>.joined(): List<Entry> =
    groupBy { it.item.identity }.values.map { same ->
        same.first().copy(
            item = same.map { it.item }.reduce { first, next -> first.completedWith(next) },
            folder = same.firstNotNullOfOrNull { it.folder },
            tags = same.flatMap { it.tags }.distinctBy(::nameKey),
        )
    }

/**
 * What is here, with what [other] has and it lacks. The counts aren't added up, or the same file twice would count
 * twice. Of a kept link the worse warning counts: a warning, unlike praise, is believed.
 */
internal fun LibraryItemEntity.completedWith(other: LibraryItemEntity): LibraryItemEntity =
    copy(
        title = title ?: other.title,
        colorLabel = colorLabel ?: other.colorLabel,
        folderId = folderId ?: other.folderId,
        scanCount = maxOf(scanCount, other.scanCount),
        createdAt = minOf(createdAt, other.createdAt),
        updatedAt = maxOf(updatedAt, other.updatedAt),
        verdict =
            listOfNotNull(verdict.asWarning(), other.verdict.asWarning().takeIf { kind == ItemKind.LINK.name })
                .maxOrNull()
                ?.name ?: verdict,
    )
