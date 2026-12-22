package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedScan
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.url.UrlInspector
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * What the result sheet shows for one code (ui-ux.md §5.2): the typed payload, the offline link check
 * when the code is or holds a link, and the saved scan when saving is on.
 */
data class ScanOutcome(
    val payload: Payload,
    val inspection: UrlInspection?,
    val saved: SavedScan?,
)

/**
 * Turns one decoded code into a [ScanOutcome]: parse, check links offline (never the network), save
 * when "Save scans automatically" is on. Parsing and checking run on [dispatcher]. The engine is built
 * on first use, so a Wi-Fi, contact or other typed code never loads it.
 */
class ProcessScannedCode(
    private val inspector: () -> UrlInspector,
    private val scans: ScanRepository,
    private val settings: SettingsRepository,
    private val dispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(
        text: String,
        format: BarcodeFormat,
        source: ItemSource,
    ): ScanOutcome {
        val (payload, inspection) =
            withContext(dispatcher) {
                val payload = PayloadParser.parse(text, format)
                payload to inspect(payload)
            }
        val saved =
            if (settings.saveScans.first()) {
                scans.save(
                    NewScan(
                        content = text,
                        contentType = payload.type,
                        format = format,
                        source = source,
                        verdict = inspection?.verdict,
                        cleanedUrl = inspection?.cleanedUrl,
                    ),
                )
            } else {
                null
            }
        return ScanOutcome(payload, inspection, saved)
    }

    /** Links are checked; plain text is checked for a link inside it, as the Check screen does. */
    private fun inspect(payload: Payload): UrlInspection? =
        when (payload) {
            is Payload.Link -> inspector().inspectOffline(payload.url)
            is Payload.Text -> inspector().inspectOffline(payload.text).takeIf { it.url != null }
            else -> null
        }
}
