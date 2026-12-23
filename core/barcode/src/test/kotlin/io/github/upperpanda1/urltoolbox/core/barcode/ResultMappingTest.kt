package io.github.upperpanda1.urltoolbox.core.barcode

import android.graphics.Point
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zxingcpp.BarcodeReader.ContentType
import zxingcpp.BarcodeReader.Format
import zxingcpp.BarcodeReader.Position
import zxingcpp.BarcodeReader.Result

/** zxing-cpp results map to plain data; decoding itself needs the native library (instrumented tests). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ResultMappingTest {
    private val position = Position(Point(0, 0), Point(1, 0), Point(1, 1), Point(0, 1), 0.0)

    private fun result(
        format: Format,
        text: String?,
        contentType: ContentType = ContentType.TEXT,
    ) = Result(
        format,
        text?.toByteArray(),
        text,
        contentType,
        position,
        0,
        null,
        null,
        null,
        0,
        -1,
        null,
        false,
        1,
        null,
    )

    @Test
    fun toDecoded_keepsTextFormatAndOrder() {
        listOf(
            result(Format.QR_CODE, "https://a.example"),
            result(Format.EAN_13, "4006381333931"),
        ).toDecoded() shouldContainExactly
            listOf(
                DecodedBarcode("https://a.example", BarcodeFormat.QR_CODE, isBinary = false),
                DecodedBarcode("4006381333931", BarcodeFormat.EAN_13, isBinary = false),
            )
    }

    @Test
    fun toDecoded_ean13StartingWithZero_isTheUpcAPrintedOnIt() {
        // zxing-cpp 3.2.2 reported a UPC-A sample as EAN-13 "0036000291452" on the emulator (2026-12-22)
        listOf(result(Format.EAN_13, "0036000291452")).toDecoded().single().let {
            it.format shouldBe BarcodeFormat.UPC_A
            it.text shouldBe "036000291452"
        }
    }

    @Test
    fun toDecoded_otherEan13_staysEan13() {
        listOf(result(Format.EAN_13, "4006381333931"), result(Format.ISBN, "9780306406157"))
            .toDecoded()
            .map { it.format to it.text } shouldContainExactly
            listOf(BarcodeFormat.EAN_13 to "4006381333931", BarcodeFormat.EAN_13 to "9780306406157")
    }

    @Test
    fun toDecoded_aZeroLedNonEanFormat_isLeftAlone() {
        listOf(result(Format.CODE_128, "0036000291452")).toDecoded().single().format shouldBe BarcodeFormat.CODE_128
    }

    @Test
    fun toDecoded_dropsEmptyAndMissingText() {
        listOf(result(Format.QR_CODE, ""), result(Format.QR_CODE, null)).toDecoded().shouldBeEmpty()
    }

    @Test
    fun toDecoded_marksBinaryContent() {
        listOf(result(Format.QR_CODE, "\u0001\u0002", ContentType.BINARY)).toDecoded().single().isBinary shouldBe true
    }

    @Test
    fun toDecoded_dropsTheSameCodeSeenTwiceInOneImage() {
        listOf(
            result(Format.QR_CODE, "x"),
            result(Format.QR_CODE, "x"),
            result(Format.DATA_MATRIX, "x"),
        ).toDecoded().map {
            it.format
        } shouldContainExactly
            listOf(BarcodeFormat.QR_CODE, BarcodeFormat.DATA_MATRIX)
    }

    @Test
    fun toBarcodeFormat_groupsVariantsUnderOneFormat() {
        Format.QR_CODE_MODEL_1.toBarcodeFormat() shouldBe BarcodeFormat.QR_CODE
        Format.QR_CODE_MODEL_2.toBarcodeFormat() shouldBe BarcodeFormat.QR_CODE
        Format.MICRO_QR_CODE.toBarcodeFormat() shouldBe BarcodeFormat.MICRO_QR_CODE
        Format.RMQR_CODE.toBarcodeFormat() shouldBe BarcodeFormat.RMQR_CODE
        Format.AZTEC_RUNE.toBarcodeFormat() shouldBe BarcodeFormat.AZTEC
        Format.MICRO_PDF_417.toBarcodeFormat() shouldBe BarcodeFormat.PDF_417
        Format.ISBN.toBarcodeFormat() shouldBe BarcodeFormat.EAN_13
        Format.ITF_14.toBarcodeFormat() shouldBe BarcodeFormat.ITF
        Format.CODE_39_EXT.toBarcodeFormat() shouldBe BarcodeFormat.CODE_39
        Format.DATA_BAR_EXP_STK.toBarcodeFormat() shouldBe BarcodeFormat.DATA_BAR_EXPANDED
        Format.DATA_BAR_LTD.toBarcodeFormat() shouldBe BarcodeFormat.DATA_BAR_LIMITED
        Format.MAXI_CODE.toBarcodeFormat() shouldBe BarcodeFormat.MAXICODE
    }

    @Test
    fun toBarcodeFormat_productFormatsAreProductCodes() {
        listOf(Format.EAN_13, Format.EAN_8, Format.UPC_A, Format.UPC_E).map {
            it.toBarcodeFormat().isProductCode
        } shouldContainExactly
            listOf(true, true, true, true)
    }

    @Test
    fun toBarcodeFormat_everyReadableFormatMapsToSomething_andUnknownToOther() {
        Format.entries.forEach { it.toBarcodeFormat() }
        Format.TELEPEN.toBarcodeFormat() shouldBe BarcodeFormat.OTHER
        Format.ALL.toBarcodeFormat() shouldBe BarcodeFormat.OTHER
    }

    @Test
    fun settings_cameraReadsOneCodeQuickly_imageImportLooksHarderForSeveral() {
        val camera = DecoderSettings.CAMERA.toOptions()
        camera.maxNumberOfSymbols shouldBe 1
        camera.tryHarder shouldBe false
        camera.tryInvert shouldBe true
        camera.tryRotate shouldBe true
        val image = DecoderSettings.IMAGE.toOptions()
        image.maxNumberOfSymbols shouldBe DecoderSettings.MAX_CODES_PER_IMAGE
        image.tryHarder shouldBe true
        image.tryInvert shouldBe true
    }

    @Test
    fun orNothing_readerThatFails_foundNoCode() {
        orNothing { error("native reader failed") } shouldBe emptyList()
    }
}
