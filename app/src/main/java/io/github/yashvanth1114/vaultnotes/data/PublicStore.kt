package io.github.yashvanth1114.vaultnotes.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Normal notes: `databases/notes.db` in the app's internal storage (invisible to file managers).
 * A locked note keeps only its title (or nothing, when titles are hidden) in clear; title and content
 * are in the encrypted `cipher` blob.
 */
class PublicStore(context: Context) : SQLiteOpenHelper(context, "notes.db", null, 3) {

    /** A row as stored. For a locked note [note] has no blocks and [cipher] holds them. */
    class Stored(val note: Note, val cipher: ByteArray?)

    /** What reminders and the widget need, without any content. */
    class Brief(
        val id: Long, val title: String, val locked: Boolean, val reminder: Long?, val preview: String,
        val hasPictures: Boolean = false,
    )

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
                deleted INTEGER,
                reminder INTEGER,
                images TEXT,
                site TEXT,
                sections INTEGER NOT NULL DEFAULT 0)""",
        )
        db.execSQL("CREATE TABLE folders(name TEXT PRIMARY KEY, created INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE notes ADD COLUMN reminder INTEGER")
            db.execSQL("ALTER TABLE notes ADD COLUMN images TEXT")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE notes ADD COLUMN site TEXT")
            db.execSQL("ALTER TABLE notes ADD COLUMN sections INTEGER NOT NULL DEFAULT 0")
        }
    }

    private fun ids(s: String?) = s?.split(',')?.filter { it.isNotEmpty() } ?: emptyList()

    private fun Cursor.longOrNull(col: String) = getColumnIndexOrThrow(col).let { if (isNull(it)) null else getLong(it) }

    private fun row(c: Cursor): Stored {
        val locked = c.getInt(c.getColumnIndexOrThrow("locked")) != 0
        val note = Note(
            id = c.getLong(c.getColumnIndexOrThrow("id")),
            title = c.getString(c.getColumnIndexOrThrow("title")) ?: "",
            blocks = if (locked) emptyList() else NoteCodec.blocksFromJson(c.getString(c.getColumnIndexOrThrow("body"))),
            color = c.getInt(c.getColumnIndexOrThrow("color")),
            pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) != 0,
            folder = c.getString(c.getColumnIndexOrThrow("folder")),
            created = c.getLong(c.getColumnIndexOrThrow("created")),
            updated = c.getLong(c.getColumnIndexOrThrow("updated")),
            deleted = c.longOrNull("deleted"),
            locked = locked,
            reminder = c.longOrNull("reminder"),
            imageIds = ids(c.getString(c.getColumnIndexOrThrow("images"))),
            site = c.getString(c.getColumnIndexOrThrow("site")),
            sections = c.getInt(c.getColumnIndexOrThrow("sections")) != 0,
        )
        val idx = c.getColumnIndex("cipher")
        val cipher = if (idx < 0 || c.isNull(idx)) null else c.getBlob(idx)
        return Stored(note, cipher)
    }

    /**
     * Notes for a list. [query] matches titles, and the text of notes that are not locked
     * (locked content is encrypted, so only a visible title can be searched).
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

    /**
     * Insert ([Note.id] == 0) or update. For a locked note pass the encrypted payload, and [hideTitle]
     * to keep the title only inside it. Returns the id.
     */
    fun save(note: Note, cipher: ByteArray? = null, hideTitle: Boolean = false): Long {
        require(!note.locked || cipher != null) { "A locked note needs its encrypted content" }
        val v = ContentValues().apply {
            if (note.locked) {
                put("title", if (hideTitle) "" else note.title)
                putNull("body"); putNull("plain"); putNull("site"); put("cipher", cipher)
            } else {
                put("title", note.title)
                put("body", NoteCodec.blocksToJson(note.blocks)); put("plain", note.plainText); put("site", note.site); putNull("cipher")
            }
            put("locked", if (note.locked) 1 else 0)
            put("sections", if (note.sections && !note.locked) 1 else 0)
            put("color", note.color)
            put("pinned", if (note.pinned) 1 else 0)
            if (note.folder != null) put("folder", note.folder) else putNull("folder")
            put("created", note.created)
            put("updated", note.updated)
            if (note.deleted != null) put("deleted", note.deleted) else putNull("deleted")
            if (note.reminder != null) put("reminder", note.reminder) else putNull("reminder")
            put("images", note.imageIds.joinToString(","))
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

    fun setReminder(id: Long, time: Long?) =
        setColumn(listOf(id), ContentValues().apply { if (time != null) put("reminder", time) else putNull("reminder") })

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

    /** Deletes trashed notes older than [olderThan]; returns their picture ids. */
    fun emptyTrash(olderThan: Long = Long.MAX_VALUE): List<String> {
        val old = readableDatabase.query(
            "notes", arrayOf("id", "images"), "deleted IS NOT NULL AND deleted < ?", arrayOf(olderThan.toString()), null, null, null,
        ).use { c -> buildList { while (c.moveToNext()) add(c.getLong(0) to ids(c.getString(1))) } }
        delete(old.map { it.first })
        return old.flatMap { it.second }
    }

    /** Locked notes can't be read once their key is lost; this removes them (erase choice). */
    fun deleteLocked() {
        writableDatabase.delete("notes", "locked = 1", null)
    }

    fun lockedIds(): List<Long> =
        readableDatabase.rawQuery("SELECT id FROM notes WHERE locked = 1", null)
            .use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }

    fun allImageIds(): Set<String> =
        readableDatabase.rawQuery("SELECT images FROM notes", null)
            .use { c -> buildSet { while (c.moveToNext()) addAll(ids(c.getString(0))) } }

    fun pendingReminders(now: Long): List<Brief> = briefs("deleted IS NULL AND reminder > $now", null)

    fun brief(id: Long): Brief? = briefs("id = $id", null).firstOrNull()

    /** Most recent notes for the widget (pinned first). */
    fun recentBriefs(limit: Int): List<Brief> = briefs("deleted IS NULL", "pinned DESC, updated DESC LIMIT $limit")

    private fun briefs(where: String, order: String?): List<Brief> =
        readableDatabase.query("notes", arrayOf("id", "title", "locked", "reminder", "plain", "images"), where, null, null, null, order)
            .use { c ->
                buildList {
                    while (c.moveToNext()) add(
                        Brief(
                            c.getLong(0), c.getString(1) ?: "", c.getInt(2) != 0,
                            if (c.isNull(3)) null else c.getLong(3),
                            (c.getString(4) ?: "").trim().take(200),
                            !c.getString(5).isNullOrBlank(),
                        ),
                    )
                }
            }

    // ---- folders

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
            "reminder", "images", "site", "sections",
        )
    }
}
