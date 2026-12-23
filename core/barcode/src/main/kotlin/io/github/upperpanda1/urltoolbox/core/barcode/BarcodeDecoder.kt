package io.github.upperpanda1.urltoolbox.core.barcode

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import zxingcpp.BarcodeReader

/** One code found in a frame or a picture. [isBinary] codes hold bytes, not text meant for reading. */
data class DecodedBarcode(
    val text: String,
    val format: BarcodeFormat,
    val isBinary: Boolean,
)

/** How hard to look: a live camera frame, or a picture the person picked. */
enum class DecoderSettings {
    CAMERA,
    IMAGE,
    ;

    companion object {
        const val MAX_CODES_PER_IMAGE = 8
    }
}

/**
 * Finds codes in camera frames and pictures. The scanner depends on this, never on zxing-cpp, so a
 * ZXing-Java fallback (ADR-0002) would replace one class. Calls block: run them off the main thread. They never
 * throw: a picture the reader chokes on holds no code.
 */
interface BarcodeDecoder {
    /** Reads a camera frame (YUV, Y plane), honouring its crop rectangle and rotation. Doesn't close it. */
    fun decode(image: ImageProxy): List<DecodedBarcode>

    fun decode(bitmap: Bitmap): List<DecodedBarcode>
}

/**
 * zxing-cpp's reader. Creating it loads the native library, so it is made on first use, never on the
 * main thread at start-up. One instance per setting; not for concurrent calls (the camera's analyser
 * runs on one thread).
 */
class ZxingCppDecoder(
    private val settings: DecoderSettings,
) : BarcodeDecoder {
    private val reader by lazy { BarcodeReader(settings.toOptions()) }

    override fun decode(image: ImageProxy): List<DecodedBarcode> = orNothing { reader.read(image).toDecoded() }

    override fun decode(bitmap: Bitmap): List<DecodedBarcode> = orNothing { reader.read(bitmap).toDecoded() }
}

/**
 * What the camera sees and what people pick can be anything, and the native reader reports trouble as a
 * RuntimeException; on the camera's thread that would end the app. Its message is dropped: it could hold content.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal inline fun orNothing(read: () -> List<DecodedBarcode>): List<DecodedBarcode> =
    try {
        read()
    } catch (e: RuntimeException) {
        emptyList()
    }
