package io.github.upperpanda1.urltoolbox.entry

import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.url.MAX_INPUT_CHARS

/** How text reached the app (ui-build-plan.md §4.10), read from the intent by the activity. */
enum class IncomingKind {
    SHARE,
    VIEW,
    CHECK_SELECTION,
    CLEAN_SELECTION,

    /** A shared picture; the text is its address. */
    PICTURE,

    /** The app icon's shortcuts and the tile (§14). */
    SCAN,
    CHECK_COPIED,
    NEW_CODE,
    OTHER,
}

/** The parts of an incoming intent the rules need, so they are plain JVM tests. */
data class IncomingIntent(
    val kind: IncomingKind,
    val text: String?,
    val readOnly: Boolean = false,
    /** The person came back by the list of recent apps, and Android repeats what opened the app once. */
    val again: Boolean = false,
)

sealed interface EntryRequest {
    data class Check(
        val text: String,
    ) : EntryRequest

    /** Replace the selection with its cleaned link and show nothing. */
    data class Clean(
        val text: String,
    ) : EntryRequest

    /** Look for codes in the picture at this address. */
    data class ReadPicture(
        val address: String,
    ) : EntryRequest

    data object Scan : EntryRequest

    /** Check what was copied; read only now, because the person asked for it. */
    data object CheckCopied : EntryRequest

    data object NewCode : EntryRequest

    data object None : EntryRequest
}

object EntryRouter {
    fun route(intent: IncomingIntent): EntryRequest =
        when (intent.kind) {
            IncomingKind.SCAN -> EntryRequest.Scan
            // Coming back isn't another tap on "Check", and what was copied since may be a password.
            IncomingKind.CHECK_COPIED -> if (intent.again) EntryRequest.None else EntryRequest.CheckCopied
            IncomingKind.NEW_CODE -> EntryRequest.NewCode
            // The right to read it was lent for the first time only.
            IncomingKind.PICTURE -> if (intent.again) EntryRequest.None else picture(intent.text)
            IncomingKind.OTHER -> EntryRequest.None
            else -> text(intent)
        }

    /** Only from another app's own shelf: a `file:` address would be opened with our rights, not with theirs. */
    private fun picture(address: String?): EntryRequest =
        address?.takeIf { it.startsWith("content://") }?.let(EntryRequest::ReadPicture) ?: EntryRequest.None

    private fun text(intent: IncomingIntent): EntryRequest {
        val whole = intent.text?.takeIf { it.isNotBlank() } ?: return EntryRequest.None
        // The engine reads no further than its limit; one character more tells the screen that there was more.
        val text = whole.take(MAX_INPUT_CHARS + 1)
        return when (intent.kind) {
            IncomingKind.VIEW -> if (isWebLink(text)) EntryRequest.Check(text) else EntryRequest.None
            IncomingKind.CLEAN_SELECTION -> if (intent.readOnly) EntryRequest.Check(text) else EntryRequest.Clean(whole)
            else -> EntryRequest.Check(text)
        }
    }

    private fun isWebLink(text: String) =
        text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true)
}

/**
 * The browsers that could open a web link. [browsers] are packages that handle a browsable https
 * view; [defaultPackage] is the one the system resolves to, if the reader chose one.
 */
data class BrowserCandidates(
    val browsers: List<String>,
    val defaultPackage: String?,
    val customTabs: Set<String>,
    val ownPackage: String,
)

sealed interface BrowserChoice {
    data class Launch(
        val packageName: String,
        val customTab: Boolean,
    ) : BrowserChoice

    data class Chooser(
        val packages: List<String>,
    ) : BrowserChoice

    data object None : BrowserChoice
}

/**
 * Open hands the link to a real browser, never back to URL Toolbox (architecture.md §4.2): the
 * reader's default if it is one, the only browser if there is one, else a chooser of real browsers.
 */
object BrowserPicker {
    fun pick(candidates: BrowserCandidates): BrowserChoice {
        val real = candidates.browsers.distinct() - candidates.ownPackage
        val target = candidates.defaultPackage?.takeIf { it in real } ?: real.singleOrNull()
        return when {
            target != null -> BrowserChoice.Launch(target, customTab = target in candidates.customTabs)
            real.isEmpty() -> BrowserChoice.None
            else -> BrowserChoice.Chooser(real)
        }
    }
}

/** A link as written in a selection, and what it becomes. */
data class CleanedLink(
    val written: String,
    val cleaned: String,
)

/** The replacement for this link, or null when cleaning took nothing out, so the text stays as written. */
fun UrlInspection.cleanedLink(): CleanedLink? {
    val changed = removedParams.isNotEmpty() || unwrappedFrom != null
    val written = matchedText
    val cleaned = cleanedUrl
    return if (changed && written != null && cleaned != null) CleanedLink(written, cleaned) else null
}

/**
 * The selection with each of [links] replaced by its cleaned form, for the Clean link text action; null
 * when there is nothing to replace, so Check opens instead. A link written without `https://` stays so.
 */
fun cleanSelection(
    selection: String,
    links: List<CleanedLink>,
): String? =
    links
        // Longest first, so a link that is the start of another never cuts it in two.
        .sortedByDescending { it.written.length }
        .fold(selection) { text, link ->
            val hasScheme = "://" in link.written.substringBefore('?')
            text.replace(link.written, if (hasScheme) link.cleaned else link.cleaned.removePrefix("https://"))
        }.takeIf { it != selection }
