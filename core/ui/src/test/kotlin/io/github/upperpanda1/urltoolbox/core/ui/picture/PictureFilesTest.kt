package io.github.upperpanda1.urltoolbox.core.ui.picture

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.github.upperpanda1.urltoolbox.core.qr.QrEncoder
import io.github.upperpanda1.urltoolbox.core.qr.QrPainter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.ints.shouldNotBeGreaterThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldMatch
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class PictureFilesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var now = System.currentTimeMillis()
    private val files = PictureFiles(context) { now }

    /** The provider remembers its folder for as long as the process lives; here every test gets a new one. */
    @Before
    fun forgetFolders() {
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (cache.get(null) as MutableMap<*, *>).clear()
    }

    private fun picture(text: String) =
        QrPainter.paint(QrEncoder.encode(text).shouldNotBeNull(), QrLook.CANDY, square = 8)

    /** What the other app reads through the address it was given. */
    private fun received(uri: Uri) =
        context.contentResolver
            .openInputStream(uri)
            .use { BitmapFactory.decodeStream(it) }
            .shouldNotBeNull()

    @Test
    fun shareable_theOtherAppGetsAPictureThatScans() {
        val uri = files.shareable(picture("বাংলা 🐛"))

        uri.scheme shouldBe "content"
        uri.authority shouldBe "${context.packageName}.pictures"
        uri.lastPathSegment.shouldNotBeNull() shouldMatch "qr-code-\\d+\\.png"
        context.contentResolver.getType(uri) shouldBe "image/png"
        received(uri).scannedText() shouldBe "বাংলা 🐛"
    }

    /** The first app may still be sending its picture when the next one is shared. */
    @Test
    fun shareable_twice_areTwoWholePictures() {
        val first = files.shareable(picture("one"))
        val second = files.shareable(picture("two"))

        first shouldNotBe second
        received(first).scannedText() shouldBe "one"
        received(second).scannedText() shouldBe "two"
    }

    /** They can hold a Wi-Fi password, so they don't pile up. */
    @Test
    fun shareable_forgetsPicturesOverAnHourOld() {
        val old = files.shareable(picture("old"))
        now += 61 * 60 * 1000L

        val new = files.shareable(picture("new"))

        shouldThrow<IOException> { received(old) }
        received(new).scannedText() shouldBe "new"
        File(context.cacheDir, "shared").list().shouldNotBeNull().size shouldNotBeGreaterThan 1
    }

    /** From Android 18 on, access to the picture isn't given unless the app says so (M4a plan, F11). */
    @Test
    fun shareIntent_givesReadAccess_andHasAPreview() {
        val uri = files.shareable(picture("one"))

        val chooser = files.shareIntent(uri, "Wi-Fi \u00B7 Cafe Pixel")

        chooser.action shouldBe Intent.ACTION_CHOOSER
        val send = IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java).shouldNotBeNull()
        send.action shouldBe Intent.ACTION_SEND
        send.type shouldBe "image/png"
        IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java) shouldBe uri
        send.getStringExtra(Intent.EXTRA_TITLE) shouldBe "Wi-Fi \u00B7 Cafe Pixel"
        send.clipData?.getItemAt(0)?.uri shouldBe uri
        send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
        send.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION shouldBe 0
    }

    @Test
    fun write_putsThePictureWhereTheReaderChose() {
        val file = File(context.cacheDir, "chosen.png").apply { createNewFile() }

        files.write(picture("saved"), Uri.fromFile(file))

        BitmapFactory.decodeFile(file.path).scannedText() shouldBe "saved"
    }

    @Test
    fun write_toAPlaceThatIsGone_isAnIoException() {
        shouldThrow<IOException> { files.write(picture("a"), Uri.fromFile(File("/nowhere/at/all.png"))) }
    }
}
