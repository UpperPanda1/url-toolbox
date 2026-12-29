package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.qr.Barcode
import io.github.upperpanda1.urltoolbox.core.qr.BarcodeEncoder
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * What one code says, and the offline link check when it is or holds a link.
 *
 * @property barcode the code itself, to be shown again; null where that can't be, and for a QR code, which the Make tab
 *   draws.
 * @property putBack of a link that was kept, the tracking parts that stay in it.
 */
data class CodeReading(
    val payload: Payload,
    val inspection: UrlInspection?,
    val barcode: Barcode? = null,
    val putBack: Set<String> = emptySet(),
)

/**
 * Reads a code's text: parses it and checks a link offline, never on the network and never saving anything, so
 * opening an old scan isn't a new one. Runs on [dispatcher]. The engine is built on first use, so a Wi-Fi,
 * contact or other typed code never loads it.
 */
class ReadCode(
    private val inspector: () -> UrlInspector,
    private val dispatcher: CoroutineDispatcher,
) {
    /** @param format null when the text didn't come from a code. */
    suspend operator fun invoke(
        text: String,
        format: BarcodeFormat?,
    ): CodeReading =
        withContext(dispatcher) {
            val payload = PayloadParser.parse(text, format ?: BarcodeFormat.QR_CODE)
            val inspection = inspect(payload)
            // `http://` alone starts like a link and isn't one: shown as the text it is, never as an empty result.
            if (payload is Payload.Link && inspection?.url == null) {
                CodeReading(Payload.Text(text), null)
            } else {
                CodeReading(payload, inspection)
            }
        }

    /** The same with its barcode: for a result on screen, not for the thousands of texts a file can hold. */
    suspend fun toShow(
        text: String,
        format: BarcodeFormat?,
    ): CodeReading {
        val reading = this(text, format)
        return withContext(dispatcher) { reading.copy(barcode = format?.let { BarcodeEncoder.encode(text, it) }) }
    }

    /**
     * A link that was kept. It stays as it was kept: what cleaning would take out now, the person had put back then,
     * or the rules have changed since.
     */
    suspend fun kept(link: String): CodeReading {
        val reading = this(link, format = null)
        val removed = reading.inspection?.removedParams.orEmpty()
        if (reading.payload !is Payload.Link || removed.isEmpty()) return reading
        return withContext(dispatcher) {
            val keep = removed.map { it.name }.toSet()
            reading.copy(inspection = inspector().inspectUrl(reading.payload.url, keep), putBack = keep)
        }
    }

    /** Links are checked; plain text is checked for links inside it, and the most worrying one counts. */
    private fun inspect(payload: Payload): UrlInspection? =
        when (payload) {
            is Payload.Link -> inspector().inspectUrl(payload.url)
            is Payload.Text -> inspector().inspectAll(payload.text).firstOrNull()
            else -> null
        }
}
