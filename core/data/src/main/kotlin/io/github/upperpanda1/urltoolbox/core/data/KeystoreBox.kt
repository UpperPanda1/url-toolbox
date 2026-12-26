package io.github.upperpanda1.urltoolbox.core.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import io.github.upperpanda1.urltoolbox.core.datastore.SecretBox
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Seals with AES-256 in GCM and a key in Android's key store, which never hands it out (M5b plan, F7 to F9). It
 * isn't tied to the screen lock, because turning that off would destroy it, nor to the separate security chip, which
 * is slower.
 *
 * @param dispatcher not the main thread: the key store can take its time.
 */
class KeystoreBox(
    private val dispatcher: CoroutineDispatcher,
) : SecretBox {
    override suspend fun seal(
        plain: ByteArray,
        owner: String,
    ): ByteArray =
        guarded {
            val cipher = Cipher.getInstance(CIPHER)
            // The key store makes the random start value itself and refuses one from the app.
            cipher.initWithSoundKey()
            cipher.updateAAD(owner.encodeToByteArray())
            cipher.iv + cipher.doFinal(plain)
        }.getOrElse { throw IOException("The phone's key store failed", it) }

    override suspend fun open(
        sealed: ByteArray,
        owner: String,
    ): ByteArray? =
        guarded {
            val key = existingKey()
            if (key == null || sealed.size <= IV_BYTES) return@guarded null
            val cipher = Cipher.getInstance(CIPHER)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
            cipher.updateAAD(owner.encodeToByteArray())
            cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
        }.getOrNull()

    /**
     * With the phone's key, or a new one when there is none or it is broken for good; what was sealed with that one
     * can't be opened anyway. Any other failure may pass, and a new key would then cost every key that is saved.
     */
    private fun Cipher.initWithSoundKey() {
        val sound =
            try {
                existingKey()?.also { init(Cipher.ENCRYPT_MODE, it) }
            } catch (_: UnrecoverableKeyException) {
                null
            } catch (_: InvalidKeyException) {
                null
            }
        if (sound == null) {
            KeyStore.getInstance(ANDROID).apply { load(null) }.deleteEntry(ALIAS)
            init(Cipher.ENCRYPT_MODE, newKey())
        }
    }

    /** Phones' key stores fail with either kind of error, and some makers' with an [IOException]. */
    private suspend fun <T> guarded(block: () -> T): Result<T> =
        withContext(dispatcher) {
            try {
                Result.success(block())
            } catch (e: GeneralSecurityException) {
                Result.failure(e)
            } catch (e: ProviderException) {
                Result.failure(e)
            } catch (e: IOException) {
                Result.failure(e)
            }
        }

    private fun existingKey(): SecretKey? =
        KeyStore.getInstance(ANDROID).apply { load(null) }.getKey(ALIAS, null) as? SecretKey

    private fun newKey(): SecretKey =
        KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID)
            .apply {
                init(
                    KeyGenParameterSpec
                        .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setKeySize(KEY_BITS)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build(),
                )
            }.generateKey()

    internal companion object {
        const val ANDROID = "AndroidKeyStore"
        const val ALIAS = "api_keys"
        private const val CIPHER = "AES/GCM/NoPadding"
        private const val KEY_BITS = 256
        private const val TAG_BITS = 128
        private const val IV_BYTES = 12
    }
}
