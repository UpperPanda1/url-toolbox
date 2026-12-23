package io.github.upperpanda1.urltoolbox.feature.scanner.camera

import android.graphics.Rect
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import io.github.upperpanda1.urltoolbox.core.barcode.BarcodeDecoder
import io.github.upperpanda1.urltoolbox.core.barcode.DecodedBarcode

/** What one camera frame held. [readMs] is how long reading it took. */
data class FrameResult(
    val code: DecodedBarcode?,
    val at: Long,
    val readMs: Long,
)

/**
 * Joins the camera to the decoder: takes the frames [FrameGate] lets through, cuts them to what the frame on screen
 * covers, and reports what they hold. Runs on the camera's own thread; [viewfinder] is read there.
 *
 * @param uptime a clock that never goes back, in milliseconds.
 */
class CodeAnalyzer(
    private val decoder: BarcodeDecoder,
    private val viewfinder: () -> Viewfinder,
    private val uptime: () -> Long,
    private val onResult: (FrameResult) -> Unit,
    private val gate: FrameGate = FrameGate(),
) : ImageAnalysis.Analyzer {
    /** Always closes [image]: the camera sends the next frame only then. */
    override fun analyze(image: ImageProxy) =
        image.use {
            val start = uptime()
            if (gate.pass(start)) {
                val region = scanRegion(image.width, image.height, image.imageInfo.rotationDegrees, viewfinder())
                image.setCropRect(Rect(region.left, region.top, region.right, region.bottom))
                val code = decoder.decode(image).firstOrNull()
                onResult(FrameResult(code, start, readMs = uptime() - start))
            }
        }
}
