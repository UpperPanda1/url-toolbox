package io.github.upperpanda1.urltoolbox.core.model

/** What a library item is (data-model.md §2). Stored by name: never rename an entry. */
enum class ItemKind {
    SCAN,

    /** A link that was looked at in Check and kept. Its text is what Open, Copy and Share used there. */
    LINK,
    GENERATED,
    SHORT_LINK,
}

/** Where an item came from. Stored by name: never rename an entry. */
enum class ItemSource { CAMERA, IMAGE, SHARE, CLIPBOARD, MANUAL, GENERATOR, SHORTENER }

/** "Keep history for" (data-model.md §5). Only scans the person hasn't kept ever expire. */
enum class HistoryRetention(
    val days: Int?,
) {
    FOREVER(null),
    DAYS_90(90),
    DAYS_30(30),
}

/**
 * An item in the library, as the result sheet and the Library tab show it. Times are epoch milliseconds;
 * [updatedAt] is when it was last scanned.
 *
 * @property service for a short link the person made, who made it; null when this version doesn't know the service.
 * @property longUrl for a short link the person made, where it goes.
 * @property look for a QR code made here, how it is drawn; null for everything else.
 * @property title the name the person gave it; with [labelColor] its label.
 */
data class SavedItem(
    val id: Long,
    val kind: ItemKind,
    val content: String,
    val contentType: ContentType,
    val format: BarcodeFormat?,
    val verdict: Verdict?,
    val cleanedUrl: String?,
    val source: ItemSource,
    val scanCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val service: ShortenerId? = null,
    val longUrl: String? = null,
    val look: QrLook? = null,
    val title: String? = null,
    val labelColor: LabelColor? = null,
    val folder: Folder? = null,
    val tags: List<Tag> = emptyList(),
) {
    /** True when this text had been scanned before, for "Scanned before · 3×". */
    val scannedBefore: Boolean get() = scanCount > 1
}
