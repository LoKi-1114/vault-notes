package io.github.yashvanth1114.vaultnotes.data

import io.github.yashvanth1114.vaultnotes.security.Crypto
import io.github.yashvanth1114.vaultnotes.security.Recovery
import java.io.File
import java.util.UUID
import javax.crypto.SecretKey

/**
 * Picture files of notes, in internal storage. A picture of a normal note is `<id>.img` (plain);
 * a picture of a locked note or a private note is `<id>.enc`, encrypted with that space's data key.
 * Normal and private pictures live in different folders (`files/images`, `no_backup/vault/images`).
 */
class ImageStore(private val dir: File) {

    private fun plain(id: String) = File(dir, "$id.img")
    private fun enc(id: String) = File(dir, "$id.enc")

    fun newId(): String = UUID.randomUUID().toString()

    fun save(bytes: ByteArray, key: SecretKey?, id: String = newId()): String {
        dir.mkdirs()
        if (key == null) Recovery.writeAtomic(plain(id), bytes) else Recovery.writeAtomic(enc(id), Crypto.seal(key, bytes))
        return id
    }

    /** The picture, or null when missing / not readable with [key]. */
    fun load(id: String, key: SecretKey?): ByteArray? = runCatching {
        if (key != null && enc(id).exists()) Crypto.open(key, enc(id).readBytes())
        else if (plain(id).exists()) plain(id).readBytes()
        else null
    }.getOrNull()

    fun exists(id: String) = plain(id).exists() || enc(id).exists()

    fun delete(id: String) {
        plain(id).delete(); enc(id).delete()
    }

    /** Re-store picture [id] (from [fromKey]) into [target] with [toKey]: used when locking/unlocking/moving notes. */
    fun moveTo(id: String, fromKey: SecretKey?, target: ImageStore, toKey: SecretKey?) {
        val bytes = load(id, fromKey) ?: return
        target.save(bytes, toKey, id)
        // Remove the old copy unless it is the file just written.
        if (target !== this) delete(id)
        else if (toKey == null) enc(id).delete() else plain(id).delete()
    }

    /** Delete files whose ids aren't in [keep] (pictures removed from notes, notes deleted for good). */
    fun sweep(keep: Set<String>) {
        // Files from the last few minutes may belong to a note that is still being written.
        val recent = System.currentTimeMillis() - 10 * 60_000L
        dir.listFiles()?.forEach { f ->
            val id = f.name.substringBeforeLast('.')
            if ((f.name.endsWith(".tmp") || id !in keep) && f.lastModified() < recent) f.delete()
        }
    }
}
