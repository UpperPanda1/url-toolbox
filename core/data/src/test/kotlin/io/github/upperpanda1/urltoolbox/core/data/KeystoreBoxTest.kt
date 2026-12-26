package io.github.upperpanda1.urltoolbox.core.data

import io.github.upperpanda1.urltoolbox.core.testing.MadeUpAndroidKeyStore
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.Security
import java.security.UnrecoverableKeyException

/** The app's own part, with a stand-in for the phone's key store; `KeystoreBoxDeviceTest` has the real one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class KeystoreBoxTest {
    private val box = KeystoreBox(Dispatchers.IO)
    private val secret = "made-up-key".encodeToByteArray()

    @Before
    fun setUp() = MadeUpAndroidKeyStore.install()

    @After
    fun tearDown() = Security.removeProvider("AndroidKeyStore")

    @Test
    fun whatIsSealed_opensAgain_butOnlyForItsOwner() =
        runBlocking<Unit> {
            val sealed = box.seal(secret, "T_LY")

            KeystoreBox(Dispatchers.IO).open(sealed, "T_LY")?.decodeToString() shouldBe "made-up-key"
            box.open(sealed, "TINYURL").shouldBeNull()
        }

    @Test
    fun theSameSecretTwice_looksDifferent() =
        runBlocking<Unit> {
            box.seal(secret, "T_LY").toList() shouldNotBe box.seal(secret, "T_LY").toList()
        }

    @Test
    fun changedOrCutOff_doesNotOpen() =
        runBlocking<Unit> {
            val sealed = box.seal(secret, "T_LY")

            box.open(sealed.also { it[sealed.size - 1]++ }, "T_LY").shouldBeNull()
            for (length in listOf(0, 5, 12, 13, 20)) box.open(sealed.copyOf(length), "T_LY").shouldBeNull()
        }

    @Test
    fun afterThePhoneLostItsKey_nothingOpens_andSealingWorksAgain() =
        runBlocking<Unit> {
            val before = box.seal(secret, "T_LY")
            MadeUpAndroidKeyStore.loseKeys()

            box.open(before, "T_LY").shouldBeNull()
            val after = box.seal(secret, "T_LY")
            box.open(after, "T_LY")?.decodeToString() shouldBe "made-up-key"
            box.open(before, "T_LY").shouldBeNull()
        }

    /** The phone says its key is broken for good: without a new one, no key could ever be saved again. */
    @Test
    fun aBrokenKeyOfThePhone_isReplacedWhenSealing() =
        runBlocking<Unit> {
            val before = box.seal(secret, "T_LY")
            MadeUpAndroidKeyStore.failure = UnrecoverableKeyException("made up")
            box.open(before, "T_LY").shouldBeNull()

            val after = box.seal(secret, "T_LY")

            box.open(after, "T_LY")?.decodeToString() shouldBe "made-up-key"
        }

    /** A key store that only fails for a moment keeps its key, or every other saved key would be lost with it. */
    @Test
    fun aKeyStoreThatFailsForAMoment_keepsItsKey() =
        runBlocking<Unit> {
            val before = box.seal(secret, "T_LY")
            MadeUpAndroidKeyStore.failure = GeneralSecurityException("busy")
            shouldThrow<IOException> { box.seal(secret, "TINYURL") }

            MadeUpAndroidKeyStore.failure = null
            box.open(before, "T_LY")?.decodeToString() shouldBe "made-up-key"
        }

    @Test
    fun aPhoneWithoutAKeyStore_saysSo_insteadOfStopping() =
        runBlocking<Unit> {
            Security.removeProvider("AndroidKeyStore")

            box.open(ByteArray(40), "T_LY").shouldBeNull()
            shouldThrow<IOException> { box.seal(secret, "T_LY") }
        }
}
