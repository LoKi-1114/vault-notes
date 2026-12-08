package io.github.yashvanth1114.vaultnotes.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * The two protected spaces. Each has its own data key, so opening one never opens the other.
 *
 * Envelope scheme: every space has a random AES-256 data key (DEK). The DEK is stored on disk only
 * wrapped (AES-GCM) by a Keystore key that the secure hardware releases for a single operation after
 * a fingerprint or the screen-lock PIN/pattern/password. The unwrapped DEK lives in memory only while
 * the space is open.
 */
enum class Space(val alias: String, val fileName: String) {
    LOCKED_NOTES("vaultnotes.locked.v1", "locked.key"),
    PRIVATE("vaultnotes.private.v1", "private.key"),
}

/** The Keystore key is gone (screen lock removed, or data copied from another phone): its notes cannot be opened. */
class KeyLostException(message: String) : Exception(message)

object Crypto {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val GCM = "AES/GCM/NoPadding"
    private const val FORMAT: Byte = 1

    /** A cipher for the fingerprint prompt to authorise: decrypts the stored DEK, or wraps a new one. */
    class Pending internal constructor(val space: Space, val cipher: Cipher, internal val creating: Boolean)

    private fun keyFile(context: Context, space: Space): File =
        File(context.noBackupFilesDir, "keys/${space.fileName}")

    fun prepare(context: Context, space: Space): Pending {
        val file = keyFile(context, space)
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val cipher = Cipher.getInstance(GCM)
        if (file.exists()) {
            val key = ks.getKey(space.alias, null) as? SecretKey
                ?: throw KeyLostException("The key for these notes is missing on this phone.")
            val data = file.readBytes()
            try {
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data, 1, 12))
            } catch (e: KeyPermanentlyInvalidatedException) {
                throw KeyLostException("The screen lock was removed, so Android erased the key for these notes.")
            }
            return Pending(space, cipher, creating = false)
        }
        // First use of this space: (re)create the hardware key.
        if (ks.containsAlias(space.alias)) ks.deleteEntry(space.alias)
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(space.alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                // 0 = every use needs a fresh fingerprint / PIN, tied to this exact cipher.
                .setUserAuthenticationParameters(
                    0, KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
                )
                // Adding a new fingerprint must not destroy everybody's notes.
                .setInvalidatedByBiometricEnrollment(false)
                .build(),
        )
        cipher.init(Cipher.ENCRYPT_MODE, gen.generateKey())
        return Pending(space, cipher, creating = true)
    }

    /** After the prompt succeeded with [pending]'s cipher: the space's data key. */
    fun complete(context: Context, pending: Pending): SecretKey {
        val file = keyFile(context, pending.space)
        return if (pending.creating) {
            val dek = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val wrapped = pending.cipher.doFinal(dek)
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.writeBytes(byteArrayOf(FORMAT) + pending.cipher.iv + wrapped)
            if (!tmp.renameTo(file)) throw IllegalStateException("Could not store the key")
            SecretKeySpec(dek, "AES")
        } else {
            val data = file.readBytes()
            val dek = pending.cipher.doFinal(data, 13, data.size - 13)
            SecretKeySpec(dek, "AES")
        }
    }

    fun hasKey(context: Context, space: Space): Boolean = keyFile(context, space).exists()

    /** Forget a space's keys (its encrypted notes must be erased too: they can never be opened again). */
    fun reset(context: Context, space: Space) {
        keyFile(context, space).delete()
        runCatching {
            val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
            if (ks.containsAlias(space.alias)) ks.deleteEntry(space.alias)
        }
    }

    // ---- content encryption with a data key (plain JCE, also runs in JVM unit tests) ----

    /** [1 format][12 iv][ciphertext + 16 tag] */
    fun seal(key: SecretKey, plain: ByteArray): ByteArray {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance(GCM)
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return byteArrayOf(FORMAT) + iv + c.doFinal(plain)
    }

    fun open(key: SecretKey, sealed: ByteArray): ByteArray {
        require(sealed.size > 13 && sealed[0] == FORMAT) { "Unknown data format" }
        val c = Cipher.getInstance(GCM)
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 1, 12))
        return c.doFinal(sealed, 13, sealed.size - 13)
    }

    fun sealText(key: SecretKey, text: String): ByteArray = seal(key, text.toByteArray(Charsets.UTF_8))
    fun openText(key: SecretKey, sealed: ByteArray): String = String(open(key, sealed), Charsets.UTF_8)
}
