package io.github.upperpanda1.urltoolbox.core.datastore

import io.github.upperpanda1.urltoolbox.core.model.ApiKey
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner.SPOO_ME
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner.TINYURL
import io.github.upperpanda1.urltoolbox.core.model.KeyOwner.T_LY
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class ApiKeyStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val key = ApiKey.of("made-up-key-1")!!
    private val other = ApiKey.of("made-up-key-2")!!
    private val file by lazy { File(folder.root, "keys.preferences_pb") }

    /** What the phone does, with a key in memory. */
    private class Box(
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(),
    ) : SecretBox {
        var broken = false

        override suspend fun seal(
            plain: ByteArray,
            owner: String,
        ): ByteArray {
            if (broken) throw IOException("no key store")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
            cipher.updateAAD(owner.toByteArray())
            return cipher.iv + cipher.doFinal(plain)
        }

        override suspend fun open(
            sealed: ByteArray,
            owner: String,
        ): ByteArray? =
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed.copyOf(12)))
                cipher.updateAAD(owner.toByteArray())
                cipher.doFinal(sealed.copyOfRange(12, sealed.size))
            } catch (_: GeneralSecurityException) {
                null
            }
    }

    private val box = Box()

    private fun <T> withKeys(
        box: SecretBox = this.box,
        file: File = this.file,
        block: suspend CoroutineScope.(ApiKeyStore) -> T,
    ): T {
        val job = SupervisorJob()
        return try {
            runBlocking { block(ApiKeyStore.of(box, CoroutineScope(Dispatchers.IO + job)) { file }) }
        } finally {
            // Waits: the file is given back only when the last bit of work has ended, and the next store needs it.
            runBlocking { job.cancelAndJoin() }
        }
    }

    @Test
    fun aSavedKey_isThereAfterARestart_andOnlyForItsService() {
        withKeys { it.save(T_LY, key) } shouldBe true

        withKeys { keys ->
            keys.saved.first() shouldBe setOf(T_LY)
            keys.read(T_LY) shouldBe StoredKey.Readable(key)
            keys.read(TINYURL) shouldBe StoredKey.None
        }
    }

    @Test
    fun everyService_hasItsOwnKey() {
        withKeys { keys ->
            val each = KeyOwner.entries.associateWith { ApiKey.of("made-up-${it.name}")!! }
            each.forEach { (owner, key) -> keys.save(owner, key) }

            each.forEach { (owner, key) -> keys.read(owner) shouldBe StoredKey.Readable(key) }
        }
    }

    @Test
    fun replaceAndRemove() {
        withKeys { keys ->
            keys.save(T_LY, key)
            keys.save(SPOO_ME, key)
            keys.save(T_LY, other)
            keys.read(T_LY) shouldBe StoredKey.Readable(other)

            keys.remove(T_LY) shouldBe true

            keys.read(T_LY) shouldBe StoredKey.None
            keys.saved.first() shouldBe setOf(SPOO_ME)
        }
    }

    /** The screen that said "not accepted" has to hear that there is another key now. */
    @Test
    fun saved_tellsAgain_whenAKeyIsReplaced() {
        withKeys { keys ->
            keys.save(T_LY, key)
            val told = keys.saved.produceIn(this)
            told.receive() shouldBe setOf(T_LY)
            keys.save(T_LY, key)
            withTimeout(5_000) { told.receive() } shouldBe setOf(T_LY)
            told.cancel()
        }
    }

    /** Each service's screen hears of its own key only, and of a new one in its place. */
    @Test
    fun has_tellsAgainForThatServiceOnly() {
        withKeys { keys ->
            val told = keys.has(T_LY).produceIn(this)
            told.receive() shouldBe false
            keys.save(SPOO_ME, key)
            keys.save(T_LY, key)
            withTimeout(5_000) { told.receive() } shouldBe true
            keys.save(T_LY, key)
            withTimeout(5_000) { told.receive() } shouldBe true
            keys.remove(T_LY)
            withTimeout(5_000) { told.receive() } shouldBe false
            told.cancel()
        }
    }

    @Test
    fun theFile_doesNotHoldTheKey() {
        withKeys { it.save(T_LY, key) }

        file.readText(Charsets.ISO_8859_1) shouldNotContain key.secret
        file.readText(Charsets.ISO_8859_1) shouldNotContain key.secret.take(6)
    }

    @Test
    fun aKeyThatCanNotBeOpened_isSaid_andCanBeReplacedOrRemoved() {
        withKeys { it.save(T_LY, key) }

        withKeys(box = Box()) { keys ->
            keys.read(T_LY) shouldBe StoredKey.Unreadable
            keys.saved.first() shouldBe setOf(T_LY)
            keys.save(T_LY, other) shouldBe true
            keys.read(T_LY) shouldBe StoredKey.Readable(other)
        }
        withKeys(box = Box()) { keys ->
            keys.remove(T_LY)
            keys.read(T_LY) shouldBe StoredKey.None
        }
    }

    /** Another service's key in its place, or nonsense, is as good as none, and never sent. */
    @Test
    fun anEntryThatIsNotThisServices_isUnreadable() {
        val asGiven =
            object : SecretBox by box {
                override suspend fun seal(
                    plain: ByteArray,
                    owner: String,
                ) = box.seal(plain, TINYURL.name)
            }
        withKeys(box = asGiven) { it.save(T_LY, key) }
        withKeys { it.read(T_LY) shouldBe StoredKey.Unreadable }

        val nonsense =
            object : SecretBox by box {
                override suspend fun open(
                    sealed: ByteArray,
                    owner: String,
                ) = "not a key\n".toByteArray()
            }
        withKeys(box = nonsense) { it.read(T_LY) shouldBe StoredKey.Unreadable }
    }

    @Test
    fun whenThePhoneCanNotSeal_theKeyBeforeStays() {
        withKeys { keys ->
            keys.save(T_LY, key)
            box.broken = true
            keys.save(T_LY, other) shouldBe false
            box.broken = false
            keys.read(T_LY) shouldBe StoredKey.Readable(key)
        }
    }

    @Test
    fun aDamagedFile_isEmpty_andCanBeWrittenAgain() {
        file.writeBytes(byteArrayOf(-1, -1, -1, 0, 7))
        withKeys { keys ->
            keys.saved.first() shouldBe emptySet()
            keys.save(T_LY, key) shouldBe true
            keys.read(T_LY) shouldBe StoredKey.Readable(key)
        }
    }

    @Test
    fun aFileThatCanNotBeRead_hasNoKeys_andSaysThatItCouldNotSave() {
        val inTheWay = folder.newFolder("dir.preferences_pb")
        withKeys(file = inTheWay) { keys ->
            keys.saved.first() shouldBe emptySet()
            keys.read(T_LY) shouldBe StoredKey.None
            keys.save(T_LY, key) shouldBe false
        }
    }

    /** Storage that fails for a moment: what is saved after that has to show. */
    @Test
    fun aFileThatCanBeReadAgain_isFollowed() {
        val inTheWay = folder.newFolder("later.preferences_pb")
        withKeys(file = inTheWay) { keys ->
            val told = keys.saved.produceIn(this)
            told.receive() shouldBe emptySet()
            inTheWay.delete()
            keys.save(T_LY, key) shouldBe true
            withTimeout(20_000) { told.consumeAsFlow().first { it == setOf(T_LY) } }
        }
    }

    @Test
    fun ownersKeepTheirNames() {
        // They are the names in the file of everyone who has a key.
        KeyOwner.entries.map { it.name } shouldBe listOf("T_LY", "TINYURL", "SPOO_ME", "VIRUSTOTAL")
    }
}
