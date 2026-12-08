package io.github.yashvanth1114.vaultnotes.security

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.MGF1ParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

class WrongPasswordException : Exception("Wrong password")

/**
 * Failsafe for the Keystore keys. Android erases Keystore keys that need the screen lock when the
 * screen lock is removed; then the data keys of private and locked notes could not be unwrapped any more.
 *
 * With a recovery password set, every data key is ALSO stored wrapped with a recovery RSA public key
 * (`<space>.rec`). The matching private key is stored encrypted with the recovery password
 * (PBKDF2-SHA256 → AES-GCM). New data keys can be protected without asking for the password (public key),
 * and only someone who knows the password can unwrap them. Recovery never touches the notes: it gets the
 * same data key back and wraps it again with a new Keystore key.
 *
 * Pure JCE on a directory, so it also runs in JVM unit tests.
 */
object Recovery {
    const val ITERATIONS = 210_000
    private const val PUB = "recovery.pub"
    private const val PRIV = "recovery.key"
    private const val MAGIC: Byte = 0x50 // 'P'
    private val OAEP = OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT)

    fun isSet(dir: File) = File(dir, PUB).exists() && File(dir, PRIV).exists()

    private fun recFile(dir: File, space: Space) = File(dir, space.fileName.removeSuffix(".key") + ".rec")

    fun hasRecord(dir: File, space: Space) = isSet(dir) && recFile(dir, space).exists()

    /** New recovery password: new key pair, and a record for every data key in [deks]. Old records are removed. */
    fun setup(dir: File, password: CharArray, deks: Map<Space, SecretKey>, bits: Int = 3072) {
        dir.mkdirs()
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(bits, SecureRandom()) }.generateKeyPair()
        Space.entries.forEach { recFile(dir, it).delete() }
        writeAtomic(File(dir, PRIV), passwordSeal(password, pair.private.encoded))
        writeAtomic(File(dir, PUB), pair.public.encoded)
        deks.forEach { (space, dek) -> addRecord(dir, space, dek) }
    }

    /** Protect a (new) data key with the recovery key. No-op when no recovery password is set. */
    fun addRecord(dir: File, space: Space, dek: SecretKey) {
        val pubFile = File(dir, PUB)
        if (!pubFile.exists()) return
        val pub: PublicKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
        val c = Cipher.getInstance("RSA/ECB/OAEPPadding")
        c.init(Cipher.ENCRYPT_MODE, pub, OAEP)
        writeAtomic(recFile(dir, space), c.doFinal(dek.encoded))
    }

    private fun privateKey(dir: File, password: CharArray): PrivateKey {
        val raw = passwordOpen(password, File(dir, PRIV).readBytes())
        return KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(raw))
    }

    /** True if [password] is the recovery password. */
    fun verify(dir: File, password: CharArray): Boolean =
        try { privateKey(dir, password); true } catch (e: WrongPasswordException) { false }

    fun changePassword(dir: File, old: CharArray, new: CharArray) {
        val priv = privateKey(dir, old)
        writeAtomic(File(dir, PRIV), passwordSeal(new, priv.encoded))
    }

    /** The data key of [space], from its record and the recovery password. */
    fun recover(dir: File, space: Space, password: CharArray): SecretKey {
        val priv = privateKey(dir, password)
        val c = Cipher.getInstance("RSA/ECB/OAEPPadding")
        c.init(Cipher.DECRYPT_MODE, priv, OAEP)
        return SecretKeySpec(c.doFinal(recFile(dir, space).readBytes()), "AES")
    }

    // ---- password-based encryption (also used for backup files)

    fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(raw, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    /** [P][16 salt][int iterations][12 iv][ciphertext+tag] */
    fun passwordSeal(password: CharArray, data: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(128, iv))
        val bos = ByteArrayOutputStream()
        DataOutputStream(bos).use { out ->
            out.writeByte(MAGIC.toInt()); out.write(salt); out.writeInt(iterations); out.write(iv)
            out.write(c.doFinal(data))
        }
        return bos.toByteArray()
    }

    fun passwordOpen(password: CharArray, blob: ByteArray): ByteArray {
        val input = DataInputStream(blob.inputStream())
        require(input.readByte() == MAGIC) { "Not a password-protected file" }
        val salt = ByteArray(16).also { input.readFully(it) }
        val iterations = input.readInt()
        require(iterations in 1..10_000_000) { "Damaged file" }
        val iv = ByteArray(12).also { input.readFully(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(128, iv))
        val headerLen = 1 + 16 + 4 + 12
        return try {
            c.doFinal(blob, headerLen, blob.size - headerLen)
        } catch (e: AEADBadTagException) {
            throw WrongPasswordException()
        }
    }

    fun writeAtomic(file: File, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) {
            file.delete()
            if (!tmp.renameTo(file)) throw IllegalStateException("Could not write ${file.name}")
        }
    }
}
