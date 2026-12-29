package io.github.upperpanda1.urltoolbox.core.data

import android.database.SQLException
import io.github.upperpanda1.urltoolbox.core.datastore.SettingsRepository
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.model.ItemSource
import io.github.upperpanda1.urltoolbox.core.model.SavedItem
import kotlinx.coroutines.flow.first

/** A code as the camera or a picture gave it. */
data class ScannedCode(
    val text: String,
    val format: BarcodeFormat,
    val source: ItemSource,
)

/** What the result sheet shows for one code (ui-build-plan.md §5.4); [saved] is null when saving is off. */
data class ScanOutcome(
    val reading: CodeReading,
    val saved: SavedItem?,
)

/** Turns one scanned code into a [ScanOutcome], and saves it when "Save scans automatically" is on. */
class ProcessScannedCode(
    private val read: ReadCode,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
) {
    suspend operator fun invoke(code: ScannedCode): ScanOutcome {
        val reading = read.toShow(code.text, code.format)
        return ScanOutcome(reading, saved = if (settings.saveScans.first()) save(code, reading) else null)
    }

    /**
     * Saves a code that was already read: the Save button, when automatic saving is off. Null when the phone can't
     * store it (it is full, say): the result still shows, unsaved, instead of the app stopping.
     */
    suspend fun save(
        code: ScannedCode,
        reading: CodeReading,
    ): SavedItem? =
        try {
            library.save(
                NewScan(
                    content = code.text,
                    contentType = reading.payload.type,
                    format = code.format,
                    source = code.source,
                    verdict = reading.inspection?.verdict,
                    cleanedUrl = reading.inspection?.cleanedUrl,
                ),
            )
        } catch (_: SQLException) {
            null
        }
}
