package io.github.upperpanda1.urltoolbox.core.barcode

import android.graphics.Point
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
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
        symbology: String? = null,
    ) = Result(
        format,
        text?.toByteArray(),
        text,
        contentType,
        position,
        0,
        null,
        symbology,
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

    /** Left: what zxing-cpp 3.2.2 gave for the code on the right (its Python package, 2026-12-29). */
    @Test
    fun toDecoded_upcE_isTheEightDigitsPrintedOnIt() {
        val read =
            mapOf(
                "0012000003455" to "01234505",
                "0012100003454" to "01234514",
                "0012200003453" to "01234523",
                "0012300000451" to "01234531",
                "0012340000053" to "01234543",
                "0012345000058" to "01234558",
                "0012345000096" to "01234596",
                "0123456000070" to "12345670",
                "0042100005264" to "04252614",
            )
        for ((given, printed) in read) {
            withClue(given) {
                listOf(result(Format.UPC_E, given)).toDecoded().single().let {
                    it.format shouldBe BarcodeFormat.UPC_E
                    it.text shouldBe printed
                    PayloadParser.parse(it.text, it.format).shouldBeInstanceOf<Payload.Product>().upcA shouldBe
                        given.drop(1)
                }
            }
        }
    }

    /** Two of them can stand for one number; which one was printed doesn't matter then. */
    @Test
    fun toDecoded_anyUpcE_keepsItsNumber() =
        runBlocking<Unit> {
            fun numberOf(code: String) =
                PayloadParser.parse(code, BarcodeFormat.UPC_E).shouldBeInstanceOf<Payload.Product>().upcA
            checkAll(2_000, Arb.int(0..19_999_999)) { n ->
                val number = numberOf(n.toString().padStart(8, '0'))
                val decoded = listOf(result(Format.UPC_E, "0$number")).toDecoded().single()
                numberOf(decoded.text) shouldBe number
            }
        }

    @Test
    fun toDecoded_upcEThatIsNoSuchNumber_isLeftAlone() {
        for (text in listOf("01234565", "4006381333931", "0036000291452", "not digits 12", "0212345000065")) {
            withClue(text) { listOf(result(Format.UPC_E, text)).toDecoded().single().text shouldBe text }
        }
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

    /** Read with zxing-cpp 3.2.2: FNC1 and "0512345678" gave these digits and "]C1", but no "(05)". */
    @Test
    fun toDecoded_aMarkThatTheTextDoesNotShow_leavesNoKindToDrawItAs() {
        fun formatOf(
            format: Format,
            text: String,
            symbology: String?,
        ) = listOf(result(format, text, symbology = symbology)).toDecoded().single().format

        formatOf(Format.CODE_128, "0512345678", "]C1") shouldBe BarcodeFormat.OTHER
        formatOf(Format.CODE_128, "A331718", "]C2") shouldBe BarcodeFormat.OTHER
        formatOf(Format.DATA_MATRIX, "8812", "]d2") shouldBe BarcodeFormat.OTHER
        formatOf(Format.AZTEC, "8812", "]z1") shouldBe BarcodeFormat.OTHER

        formatOf(Format.CODE_128, "(01)04006381333931", "]C1") shouldBe BarcodeFormat.CODE_128
        formatOf(Format.CODE_128, "0512345678", "]C0") shouldBe BarcodeFormat.CODE_128
        formatOf(Format.DATA_MATRIX, "hello", "]d1") shouldBe BarcodeFormat.DATA_MATRIX
        formatOf(Format.EAN_13, "4006381333931", "]E0") shouldBe BarcodeFormat.EAN_13
        formatOf(Format.QR_CODE, "hello", "]Q1") shouldBe BarcodeFormat.QR_CODE
    }
}
