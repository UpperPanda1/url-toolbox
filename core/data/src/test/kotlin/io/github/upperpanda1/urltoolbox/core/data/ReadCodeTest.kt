package io.github.upperpanda1.urltoolbox.core.data

import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttp
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Robolectric for the same reason as in [ProcessScannedCodeTest]. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ReadCodeTest {
    @Before
    fun setUp() = OkHttp.initialize(ApplicationProvider.getApplicationContext())

    private fun TestScope.readCode() = ReadCode({ UrlEngineFactory.create() }, StandardTestDispatcher(testScheduler))

    @Test
    fun toShow_hasTheBarcodeThatWasScanned() =
        runTest {
            readCode()
                .toShow("4006381333931", BarcodeFormat.EAN_13)
                .barcode
                .shouldNotBeNull()
                .isLinear shouldBe
                true
        }

    /** An import file can hold ten thousand of them, and none is looked at. */
    @Test
    fun withoutToShow_noBarcodeIsMade() =
        runTest { readCode()("4006381333931", BarcodeFormat.EAN_13).barcode.shouldBeNull() }

    @Test
    fun toShow_saysTheSameOtherwise() =
        runTest {
            val read = readCode()
            val text = "See https://www.example.org/lemon"
            val shown = read.toShow(text, BarcodeFormat.DATA_MATRIX)
            shown.copy(barcode = null) shouldBe read(text, BarcodeFormat.DATA_MATRIX)
        }

    @Test
    fun toShow_ofALinkThatWasNeverACode_hasNone() =
        runTest { readCode().toShow("https://www.example.org/lemon", null).barcode.shouldBeNull() }
}
