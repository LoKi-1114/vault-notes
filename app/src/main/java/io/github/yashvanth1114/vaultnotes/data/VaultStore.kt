package io.github.yashvanth1114.vaultnotes.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import io.github.yashvanth1114.vaultnotes.security.Crypto
import java.io.File
import javax.crypto.SecretKey

/**
 * Private notes: a separate database at `no_backup/vault/vault.db` in internal storage. Every note's
 * title, content and colour are one AES-GCM blob encrypted with the private space's data key; the
 * row itself only keeps the id, dates and the pin flag.
 */
class VaultStore(context: Context) : SQLiteOpenHelper(
    context,
    File(context.noBackupFilesDir, "vault").apply { mkdirs() }.resolve("vault.db").path,
    null,
    1,
) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.rawQuery("PRAGMA secure_delete = ON", null).use { it.moveToFirst() }
        db.disableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE vault(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                blob BLOB NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0,
                created INTEGER NOT NULL,
                updated INTEGER NOT NULL,
                deleted INTEGER)""",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** Every private note (trash included), decrypted. Notes that fail to decrypt are skipped. */
    fun all(key: SecretKey): List<Note> =
        readableDatabase.query("vault", null, null, null, null, null, null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val base = Note(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) != 0,
                        created = c.getLong(c.getColumnIndexOrThrow("created")),
                        updated = c.getLong(c.getColumnIndexOrThrow("updated")),
                        deleted = c.getColumnIndexOrThrow("deleted").let { if (c.isNull(it)) null else c.getLong(it) },
                    )
                    val blob = c.getBlob(c.getColumnIndexOrThrow("blob"))
                    runCatching { NoteCodec.fromVaultPayload(Crypto.openText(key, blob), base) }
                        .onSuccess { add(it) }
                }
            }
        }

    fun save(note: Note, key: SecretKey): Long {
        val v = ContentValues().apply {
            put("blob", Crypto.sealText(key, NoteCodec.vaultPayload(note)))
            put("pinned", if (note.pinned) 1 else 0)
            put("created", note.created)
            put("updated", note.updated)
            if (note.deleted != null) put("deleted", note.deleted) else putNull("deleted")
        }
        val db = writableDatabase
        return if (note.id == 0L) db.insertOrThrow("vault", null, v)
        else {
            db.update("vault", v, "id = ?", arrayOf(note.id.toString())); note.id
        }
    }

    fun delete(ids: Collection<Long>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) db.delete("vault", "id = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun count(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM vault", null).use { it.moveToFirst(); it.getInt(0) }

    fun deleteAll() {
        writableDatabase.delete("vault", null, null)
    }
}
