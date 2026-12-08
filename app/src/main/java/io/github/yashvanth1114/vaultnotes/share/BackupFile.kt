package io.github.yashvanth1114.vaultnotes.share

import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteCodec
import io.github.yashvanth1114.vaultnotes.security.Recovery
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * A backup of every note: a zip (notes.json + images/<id>) encrypted with a password
 * (PBKDF2 + AES-GCM, see [Recovery.passwordSeal]), behind a short header. Pure JVM code (unit-tested).
 */
object BackupFile {
    private val MAGIC = "VNBK".toByteArray()
    private const val VERSION: Byte = 1
    const val EXTENSION = "vnbackup"

    class Content(
        val notes: List<Note>,
        val privateNotes: List<Note>,
        val folders: List<String>,
        val privateFolders: List<String>,
        /** Picture bytes (plain) by id. */
        val images: Map<String, ByteArray>,
        val created: Long = System.currentTimeMillis(),
    )

    fun write(content: Content, password: CharArray): ByteArray {
        val json = JSONObject()
            .put("format", 1)
            .put("created", content.created)
            .put("notes", JSONArray().apply { content.notes.forEach { put(NoteCodec.noteToJson(it)) } })
            .put("private", JSONArray().apply { content.privateNotes.forEach { put(NoteCodec.noteToJson(it)) } })
            .put("folders", JSONArray(content.folders))
            .put("privateFolders", JSONArray(content.privateFolders))
        val zipBytes = ByteArrayOutputStream().also { bos ->
            ZipOutputStream(bos).use { zip ->
                zip.putNextEntry(ZipEntry("notes.json"))
                zip.write(json.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                content.images.forEach { (id, bytes) ->
                    zip.putNextEntry(ZipEntry("images/$id"))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
        }.toByteArray()
        return MAGIC + VERSION + Recovery.passwordSeal(password, zipBytes)
    }

    fun isBackup(bytes: ByteArray) = bytes.size > 5 && bytes.copyOfRange(0, 4).contentEquals(MAGIC)

    /** Throws [io.github.yashvanth1114.vaultnotes.security.WrongPasswordException] for a wrong password. */
    fun read(bytes: ByteArray, password: CharArray): Content {
        require(isBackup(bytes)) { "This isn't a Vault Notes backup file." }
        require(bytes[4] == VERSION) { "This backup was made by a newer version of the app." }
        val zipBytes = Recovery.passwordOpen(password, bytes.copyOfRange(5, bytes.size))
        var json: JSONObject? = null
        val images = HashMap<String, ByteArray>()
        ZipInputStream(zipBytes.inputStream()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                val data = zip.readBytes()
                when {
                    e.name == "notes.json" -> json = JSONObject(String(data, Charsets.UTF_8))
                    e.name.startsWith("images/") -> images[e.name.removePrefix("images/")] = data
                }
            }
        }
        val j = json ?: error("The backup has no notes.")
        fun notes(key: String) = j.optJSONArray(key)?.let { a -> (0 until a.length()).map { NoteCodec.noteFromJson(a.getJSONObject(it)) } } ?: emptyList()
        fun strings(key: String) = j.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
        return Content(notes("notes"), notes("private"), strings("folders"), strings("privateFolders"), images, j.optLong("created"))
    }
}
