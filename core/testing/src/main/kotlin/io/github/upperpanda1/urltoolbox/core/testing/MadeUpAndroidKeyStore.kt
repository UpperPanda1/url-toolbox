package io.github.upperpanda1.urltoolbox.core.testing

import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.Key
import java.security.KeyStoreSpi
import java.security.NoSuchAlgorithmException
import java.security.Provider
import java.security.ProviderException
import java.security.SecureRandom
import java.security.Security
import java.security.UnrecoverableKeyException
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.KeyGenerator
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey

/**
 * A stand-in for Android's key store, which JVM tests don't have: the app's own code asks for "AndroidKeyStore" and
 * gets keys in memory. It says nothing about the real one, which `KeystoreBoxDeviceTest` tries on the emulators.
 */
object MadeUpAndroidKeyStore {
    private const val NAME = "AndroidKeyStore"
    private val keys = ConcurrentHashMap<String, SecretKey>()

    /** What [KeyStoreSpi.engineGetKey] throws instead of giving a key it has. */
    var failure: GeneralSecurityException? = null

    fun install() {
        keys.clear()
        failure = null
        if (Security.getProvider(NAME) == null) Security.addProvider(MadeUpProvider())
    }

    /** As after a repair: the phone has lost its key. */
    fun loseKeys() = keys.clear()

    @Suppress("DEPRECATION") // The constructor that replaces it isn't in Android's Java 8.
    private class MadeUpProvider : Provider(NAME, 1.0, "made up for tests") {
        init {
            put("KeyStore.$NAME", Store::class.java.name)
            put("KeyGenerator.AES", Generator::class.java.name)
        }
    }

    class Generator : KeyGeneratorSpi() {
        private var alias = ""

        override fun engineInit(random: SecureRandom?) = Unit

        override fun engineInit(
            params: AlgorithmParameterSpec,
            random: SecureRandom?,
        ) {
            // KeyGenParameterSpec is Android's own, and this module is plain Kotlin.
            alias = params.javaClass.getMethod("getKeystoreAlias").invoke(params) as String
        }

        override fun engineInit(
            keysize: Int,
            random: SecureRandom?,
        ) = Unit

        override fun engineGenerateKey(): SecretKey {
            val usual = Security.getProviders("KeyGenerator.AES").first { it.name != NAME }
            return KeyGenerator.getInstance("AES", usual).generateKey().also { keys[alias] = it }
        }
    }

    @Suppress("TooManyFunctions") // As many as KeyStoreSpi asks for.
    class Store : KeyStoreSpi() {
        override fun engineGetKey(
            alias: String,
            password: CharArray?,
        ): Key? =
            keys[alias]?.also {
                when (val problem = failure) {
                    is UnrecoverableKeyException, is NoSuchAlgorithmException -> throw problem
                    null -> Unit
                    else -> throw ProviderException(problem)
                }
            }

        override fun engineContainsAlias(alias: String) = keys.containsKey(alias)

        override fun engineDeleteEntry(alias: String) {
            keys.remove(alias)
            failure = null
        }

        override fun engineAliases(): Enumeration<String> = Collections.enumeration(keys.keys)

        override fun engineSize() = keys.size

        override fun engineIsKeyEntry(alias: String) = keys.containsKey(alias)

        override fun engineLoad(
            stream: InputStream?,
            password: CharArray?,
        ) = Unit

        override fun engineStore(
            stream: OutputStream?,
            password: CharArray?,
        ) = Unit

        override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null

        override fun engineGetCertificate(alias: String): Certificate? = null

        override fun engineGetCreationDate(alias: String): Date? = null

        override fun engineIsCertificateEntry(alias: String) = false

        override fun engineGetCertificateAlias(cert: Certificate?): String? = null

        override fun engineSetKeyEntry(
            alias: String,
            key: Key,
            password: CharArray?,
            chain: Array<out Certificate>?,
        ) = throw UnsupportedOperationException()

        override fun engineSetKeyEntry(
            alias: String,
            key: ByteArray,
            chain: Array<out Certificate>?,
        ) = throw UnsupportedOperationException()

        override fun engineSetCertificateEntry(
            alias: String,
            cert: Certificate?,
        ) = throw UnsupportedOperationException()
    }
}
