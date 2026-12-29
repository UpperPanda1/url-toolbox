package io.github.upperpanda1.urltoolbox.core.data.transfer

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException

/** The largest file that is read or written, about 30,000 items. Taken apart it needs many times that in memory. */
const val MAX_FILE_BYTES = 8 * 1024 * 1024

/**
 * The library as a file (data-model.md §6). A file can come from anywhere, so every part may be missing: one entry
 * without its text must not make the others unreadable.
 *
 * @property version rises only when an older app would read a file wrongly, not for one more field.
 * @property folders each with the name of the folder it is in, if any, before its own. The empty ones, too.
 */
@Serializable
internal data class LibraryFile(
    val app: String? = null,
    val version: Int = 0,
    val exported: String? = null,
    val folders: List<List<String>> = emptyList(),
    val tags: List<String> = emptyList(),
    val items: List<FileItem> = emptyList(),
)

/**
 * One item. What the app can work out itself isn't here: its type, its cleaned link and what the check says about it.
 * So a file can't call a link safe.
 *
 * @property warning of a link that was kept: "CAUTION" or "DANGER", which a trace or a scanner may have said and no
 *   offline check would find again. A file may warn, but not reassure.
 * @property last when it was last scanned or made.
 * @property ending of a short link, when the person chose it.
 */
@Serializable
internal data class FileItem(
    val kind: String? = null,
    val content: String? = null,
    val format: String? = null,
    val source: String? = null,
    val name: String? = null,
    val color: String? = null,
    val folder: List<String>? = null,
    val tags: List<String> = emptyList(),
    val scans: Long = 1,
    val created: String? = null,
    val last: String? = null,
    val service: String? = null,
    val longUrl: String? = null,
    val ending: String? = null,
    val look: String? = null,
    val warning: String? = null,
)

/** What a file turned out to be. */
internal sealed interface Decoded {
    data class Ours(
        val file: LibraryFile,
    ) : Decoded

    data object NotOurs : Decoded

    data object Damaged : Decoded

    data object Newer : Decoded

    data object TooBig : Decoded
}

/** What every version of the file has, read on its own because a later one may have changed all the rest. */
@Serializable
private data class Head(
    val app: String? = null,
    val version: Int = 0,
)

internal const val APP = "url-toolbox"
internal const val VERSION = 1

private const val BEGINNING = 200
private const val HEX = 16
private const val BYTE_ORDER_MARK = "\uFEFF"
private val OUR_NAME = Regex("\"app\"\\s*:\\s*\"$APP\"")

/** Far more items than fit into a file that has anything in them: `{},{},{}…` would only fill the memory. */
private const val MAX_PARTS = 500_000

private val HALF_A_LETTER = Regex("[\\uD800-\\uDBFF](?![\\uDC00-\\uDFFF])|(?<![\\uD800-\\uDBFF])[\\uDC00-\\uDFFF]")

/** With line breaks, so that a person can look into the file. */
@OptIn(ExperimentalSerializationApi::class)
private val json =
    Json {
        prettyPrint = true
        prettyPrintIndent = " "
        ignoreUnknownKeys = true
        // `null` where a list or a number belongs is as if nothing were there.
        coerceInputValues = true
    }

/** Half an emoji can't be written in UTF-8 and would become a question mark: escaped, it comes back as it was. */
internal fun LibraryFile.encode(): ByteArray =
    json
        .encodeToString(LibraryFile.serializer(), this)
        .replace(HALF_A_LETTER) { "\\u" + it.value[0].code.toString(HEX) }
        .toByteArray()

internal fun String.hasHalfALetter(): Boolean = HALF_A_LETTER.containsMatchIn(this)

/** Reads a file that may be anything. Never throws. */
internal fun decode(bytes: ByteArray): Decoded {
    if (bytes.size > MAX_FILE_BYTES) return Decoded.TooBig
    val text = bytes.text()?.removePrefix(BYTE_ORDER_MARK)
    val head = text?.parsed(Head.serializer())
    return when {
        text == null || head == null -> if (bytes.beginLikeOurs()) Decoded.Damaged else Decoded.NotOurs
        head.app != APP -> Decoded.NotOurs
        head.version > VERSION -> Decoded.Newer
        head.version < 1 -> Decoded.Damaged
        text.count { it == '{' } > MAX_PARTS -> Decoded.TooBig
        else -> text.parsed(LibraryFile.serializer())?.let(Decoded::Ours) ?: Decoded.Damaged
    }
}

/** Null when it isn't UTF-8. Read regardless, some letters would silently become others. */
private fun ByteArray.text(): String? =
    try {
        Charsets.UTF_8
            .newDecoder()
            .decode(ByteBuffer.wrap(this))
            .toString()
    } catch (_: CharacterCodingException) {
        null
    }

/** The message of the exception holds a part of the file, so it goes nowhere. */
private fun <T> String.parsed(serializer: KSerializer<T>): T? =
    try {
        json.decodeFromString(serializer, this)
    } catch (_: IllegalArgumentException) {
        null
    }

private fun ByteArray.beginLikeOurs(): Boolean =
    OUR_NAME.containsMatchIn(decodeToString(endIndex = minOf(size, BEGINNING)))
