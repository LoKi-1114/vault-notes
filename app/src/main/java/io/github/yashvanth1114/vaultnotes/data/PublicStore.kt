package io.github.yashvanth1114.vaultnotes.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Normal notes: `databases/notes.db` in the app's internal storage (invisible to file managers).
 * A locked note keeps only its title in clear; its content is the `cipher` blob.
 */
class PublicStore(context: Context) : SQLiteOpenHelper(context, "notes.db", null, 1) {

    /** A row as stored. For a locked note [note] has no blocks and [cipher] holds them. */
    class Stored(val note: Note, val cipher: ByteArray?)

    override fun onConfigure(db: SQLiteDatabase) {
        // Overwrite deleted content instead of leaving it in free pages, and no WAL file with old copies:
        // when a note is locked, its plain text really disappears from the file.
        db.rawQuery("PRAGMA secure_delete = ON", null).use { it.moveToFirst() }
        db.disableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE notes(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL DEFAULT '',
                body TEXT,
                plain TEXT,
                cipher BLOB,
                locked INTEGER NOT NULL DEFAULT 0,
                color INTEGER NOT NULL DEFAULT 0,
                pinned INTEGER NOT NULL DEFAULT 0,
                folder TEXT,
                created INTEGER NOT NULL,
                updated INTEGER NOT NULL,
                deleted INTEGER)""",
        )
        db.execSQL("CREATE TABLE folders(name TEXT PRIMARY KEY, created INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    private fun row(c: Cursor): Stored {
        val locked = c.getInt(c.getColumnIndexOrThrow("locked")) != 0
        val deleted = c.getColumnIndexOrThrow("deleted").let { if (c.isNull(it)) null else c.getLong(it) }
        val note = Note(
            id = c.getLong(c.getColumnIndexOrThrow("id")),
            title = c.getString(c.getColumnIndexOrThrow("title")) ?: "",
            blocks = if (locked) emptyList() else NoteCodec.blocksFromJson(c.getString(c.getColumnIndexOrThrow("body"))),
            color = c.getInt(c.getColumnIndexOrThrow("color")),
            pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) != 0,
            folder = c.getString(c.getColumnIndexOrThrow("folder")),
            created = c.getLong(c.getColumnIndexOrThrow("created")),
            updated = c.getLong(c.getColumnIndexOrThrow("updated")),
            deleted = deleted,
            locked = locked,
        )
        val cipher = c.getColumnIndexOrThrow("cipher").let { if (c.isNull(it)) null else c.getBlob(it) }
        return Stored(note, cipher)
    }

    /**
     * Notes for a list. [query] matches titles, and the text of notes that are not locked
     * (locked content is encrypted, so only its title can be searched).
     */
    fun list(trash: Boolean, query: String = "", folder: String? = null): List<Note> {
        val where = StringBuilder(if (trash) "deleted IS NOT NULL" else "deleted IS NULL")
        val args = ArrayList<String>()
        val q = query.trim()
        if (q.isNotEmpty()) {
            val like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
            where.append(" AND (title LIKE ? ESCAPE '\\' OR (locked = 0 AND plain LIKE ? ESCAPE '\\'))")
            args += like; args += like
        }
        if (folder != null) {
            where.append(" AND folder = ?"); args += folder
        }
        return readableDatabase.query(
            "notes", COLS_NO_CIPHER, where.toString(), args.toTypedArray(), null, null, "updated DESC",
        ).use { c -> buildList { while (c.moveToNext()) add(row(c).note) } }
    }

    fun get(id: Long): Stored? =
        readableDatabase.query("notes", null, "id = ?", arrayOf(id.toString()), null, null, null)
            .use { c -> if (c.moveToFirst()) row(c) else null }

    /** Insert ([Note.id] == 0) or update. For a locked note pass the encrypted blocks. Returns the id. */
    fun save(note: Note, cipher: ByteArray? = null): Long {
        require(!note.locked || cipher != null) { "A locked note needs its encrypted content" }
        val v = ContentValues().apply {
            put("title", note.title)
            if (note.locked) {
                putNull("body"); putNull("plain"); put("cipher", cipher)
            } else {
                put("body", NoteCodec.blocksToJson(note.blocks)); put("plain", note.plainText); putNull("cipher")
            }
            put("locked", if (note.locked) 1 else 0)
            put("color", note.color)
            put("pinned", if (note.pinned) 1 else 0)
            if (note.folder != null) put("folder", note.folder) else putNull("folder")
            put("created", note.created)
            put("updated", note.updated)
            if (note.deleted != null) put("deleted", note.deleted) else putNull("deleted")
        }
        val db = writableDatabase
        return if (note.id == 0L) db.insertOrThrow("notes", null, v)
        else {
            db.update("notes", v, "id = ?", arrayOf(note.id.toString())); note.id
        }
    }

    private fun setColumn(ids: Collection<Long>, values: ContentValues) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) db.update("notes", values, "id = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun setPinned(ids: Collection<Long>, pinned: Boolean) =
        setColumn(ids, ContentValues().apply { put("pinned", if (pinned) 1 else 0) })

    fun setColor(ids: Collection<Long>, color: Int) = setColumn(ids, ContentValues().apply { put("color", color) })

    fun setFolder(ids: Collection<Long>, folder: String?) =
        setColumn(ids, ContentValues().apply { if (folder != null) put("folder", folder) else putNull("folder") })

    fun trash(ids: Collection<Long>) =
        setColumn(ids, ContentValues().apply { put("deleted", System.currentTimeMillis()) })

    fun restore(ids: Collection<Long>) = setColumn(ids, ContentValues().apply { putNull("deleted") })

    fun delete(ids: Collection<Long>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) db.delete("notes", "id = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun emptyTrash(olderThan: Long = Long.MAX_VALUE) {
        writableDatabase.delete("notes", "deleted IS NOT NULL AND deleted < ?", arrayOf(olderThan.toString()))
    }

    /** Locked notes can't be read once their key is lost; this removes them (Settings → reset). */
    fun deleteLocked() {
        writableDatabase.delete("notes", "locked = 1", null)
    }

    // ---- folders ----

    fun folders(): List<String> {
        val names = LinkedHashSet<String>()
        readableDatabase.rawQuery("SELECT name FROM folders ORDER BY created", null)
            .use { c -> while (c.moveToNext()) names += c.getString(0) }
        readableDatabase.rawQuery("SELECT DISTINCT folder FROM notes WHERE folder IS NOT NULL", null)
            .use { c -> while (c.moveToNext()) names += c.getString(0) }
        return names.toList()
    }

    fun addFolder(name: String) {
        writableDatabase.insertWithOnConflict(
            "folders", null,
            ContentValues().apply { put("name", name); put("created", System.currentTimeMillis()) },
            SQLiteDatabase.CONFLICT_IGNORE,
        )
    }

    fun renameFolder(old: String, new: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("folders", "name = ?", arrayOf(old))
            db.insertWithOnConflict(
                "folders", null,
                ContentValues().apply { put("name", new); put("created", System.currentTimeMillis()) },
                SQLiteDatabase.CONFLICT_IGNORE,
            )
            db.update("notes", ContentValues().apply { put("folder", new) }, "folder = ?", arrayOf(old))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** The notes stay; they just leave the folder. */
    fun deleteFolder(name: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("folders", "name = ?", arrayOf(name))
            db.update("notes", ContentValues().apply { putNull("folder") }, "folder = ?", arrayOf(name))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private companion object {
        val COLS_NO_CIPHER = arrayOf(
            "id", "title", "body", "locked", "color", "pinned", "folder", "created", "updated", "deleted",
        )
    }
}
