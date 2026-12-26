package io.github.upperpanda1.urltoolbox.core.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore

/** With the phone's own key store, which JVM tests don't have. */
@RunWith(AndroidJUnit4::class)
class KeystoreBoxDeviceTest {
    private val box = KeystoreBox(Dispatchers.IO)
    private val secret = "made-up-key".toByteArray()

    @Before
    @After
    fun forget() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry("api_keys")

    @Test
    fun whatIsSealed_opensAgain_butOnlyForItsOwner() {
        runBlocking {
            val sealed = box.seal(secret, "T_LY")
            assertArrayEquals(secret, KeystoreBox(Dispatchers.IO).open(sealed, "T_LY"))
            assertNull(box.open(sealed, "TINYURL"))
            assertFalse(sealed.contentEquals(box.seal(secret, "T_LY")))
        }
    }

    @Test
    fun afterThePhoneLostItsKey_nothingOpens_andSealingWorksAgain() {
        runBlocking {
            val before = box.seal(secret, "T_LY")
            forget()
            assertNull(box.open(before, "T_LY"))
            assertArrayEquals(secret, box.open(box.seal(secret, "T_LY"), "T_LY"))
            assertNull(box.open(before, "T_LY"))
        }
    }
}
