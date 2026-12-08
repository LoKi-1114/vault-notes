package io.github.yashvanth1114.vaultnotes.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import io.github.yashvanth1114.vaultnotes.security.Crypto
import org.json.JSONArray
import java.io.File
import javax.crypto.SecretKey

/**
 * Private notes: a separate database at `no_backup/vault/vault.db` in internal storage. Every note's
 * title, content, colour and folder are one AES-GCM blob encrypted with the private space's data key; the
 * row itself only keeps the id, dates, pin flag, reminder time and random picture ids.
 * Private folder names are an encrypted list in the `meta` table.
 */
class VaultStore(context: Context) : SQLiteOpenHelper(
    context,
    File(context.noBackupFilesDir, "vault").apply { mkdirs() }.resolve("vault.db").path,
    null,
    2,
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
                deleted INTEGER,
                reminder INTEGER,
                images TEXT)""",
        )
        db.execSQL("CREATE TABLE meta(k TEXT PRIMARY KEY, blob BLOB NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE vault ADD COLUMN reminder INTEGER")
            db.execSQL("ALTER TABLE vault ADD COLUMN images TEXT")
            db.execSQL("CREATE TABLE meta(k TEXT PRIMARY KEY, blob BLOB NOT NULL)")
        }
    }

    private fun ids(s: String?) = s?.split(',')?.filter { it.isNotEmpty() } ?: emptyList()

    /** Every private note (trash included), decrypted. Notes that fail to decrypt are skipped. */
    fun all(key: SecretKey): List<Note> =
        readableDatabase.query("vault", null, null, null, null, null, null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    fun long(col: String) = c.getColumnIndexOrThrow(col).let { if (c.isNull(it)) null else c.getLong(it) }
                    val base = Note(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) != 0,
                        created = c.getLong(c.getColumnIndexOrThrow("created")),
                        updated = c.getLong(c.getColumnIndexOrThrow("updated")),
                        deleted = long("deleted"),
                        reminder = long("reminder"),
                        imageIds = ids(c.getString(c.getColumnIndexOrThrow("images"))),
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
            if (note.reminder != null) put("reminder", note.reminder) else putNull("reminder")
            put("images", note.imageIds.joinToString(","))
        }
        val db = writableDatabase
        return if (note.id == 0L) db.insertOrThrow("vault", null, v)
        else {
            db.update("vault", v, "id = ?", arrayOf(note.id.toString())); note.id
        }
    }

    fun setReminder(id: Long, time: Long?) {
        writableDatabase.update(
            "vault",
            ContentValues().apply { if (time != null) put("reminder", time) else putNull("reminder") },
            "id = ?", arrayOf(id.toString()),
        )
    }

    /** (id, time) of future reminders: needs no key, and reveals nothing but the time. */
    fun pendingReminders(now: Long): List<Pair<Long, Long>> =
        readableDatabase.rawQuery("SELECT id, reminder FROM vault WHERE deleted IS NULL AND reminder > $now", null)
            .use { c -> buildList { while (c.moveToNext()) add(c.getLong(0) to c.getLong(1)) } }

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

    fun allImageIds(): Set<String> =
        readableDatabase.rawQuery("SELECT images FROM vault", null)
            .use { c -> buildSet { while (c.moveToNext()) addAll(ids(c.getString(0))) } }

    fun count(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM vault", null).use { it.moveToFirst(); it.getInt(0) }

    fun deleteAll() {
        writableDatabase.delete("vault", null, null)
        writableDatabase.delete("meta", null, null)
    }

    // ---- private folders (an encrypted list)

    fun folders(key: SecretKey): List<String> =
        readableDatabase.rawQuery("SELECT blob FROM meta WHERE k = 'folders'", null).use { c ->
            if (!c.moveToFirst()) emptyList()
            else runCatching {
                val a = JSONArray(Crypto.openText(key, c.getBlob(0)))
                (0 until a.length()).map { a.getString(it) }
            }.getOrDefault(emptyList())
        }

    fun saveFolders(key: SecretKey, names: List<String>) {
        writableDatabase.insertWithOnConflict(
            "meta", null,
            ContentValues().apply {
                put("k", "folders")
                put("blob", Crypto.sealText(key, JSONArray(names).toString()))
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }
}
