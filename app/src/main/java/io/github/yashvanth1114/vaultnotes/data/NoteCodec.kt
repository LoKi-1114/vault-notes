package io.github.yashvanth1114.vaultnotes.data

import org.json.JSONArray
import org.json.JSONObject

/** JSON forms of note content. */
object NoteCodec {

    fun blocksArray(blocks: List<Block>): JSONArray {
        val arr = JSONArray()
        for (b in blocks) {
            val o = JSONObject()
            when (b) {
                is Block.Text -> {
                    o.put("t", "x").put("s", b.text)
                    if (b.spans.isNotEmpty()) o.put("m", JSONArray().apply {
                        b.spans.forEach { put(JSONArray().put(it.start).put(it.end).put(it.style.code)) }
                    })
                }
                is Block.Check -> o.put("t", "c").put("s", b.text).put("d", b.done)
                is Block.Image -> {
                    o.put("t", "i").put("id", b.id).put("w", b.width).put("h", b.height)
                    if (b.sketch != null) o.put("k", b.sketch)
                }
            }
            arr.put(o)
        }
        return arr
    }

    fun blocksToJson(blocks: List<Block>): String = blocksArray(blocks).toString()

    fun blocksFrom(arr: JSONArray?): List<Block> {
        if (arr == null) return listOf(Block.Text(""))
        val out = ArrayList<Block>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val s = o.optString("s", "")
            out += when (o.optString("t")) {
                "c" -> Block.Check(s, o.optBoolean("d", false))
                "i" -> Block.Image(o.getString("id"), o.optInt("w"), o.optInt("h"), o.optString("k").ifEmpty { null })
                else -> {
                    val m = o.optJSONArray("m")
                    val spans = if (m == null) emptyList() else (0 until m.length()).mapNotNull { j ->
                        val a = m.getJSONArray(j)
                        Style.of(a.getString(2))?.let { st -> Span(a.getInt(0), a.getInt(1), st) }
                    }
                    Block.Text(s, SpanOps.clean(spans, s.length))
                }
            }
        }
        return out.ifEmpty { listOf(Block.Text("")) }
    }

    fun blocksFromJson(json: String?): List<Block> =
        if (json.isNullOrEmpty()) listOf(Block.Text("")) else blocksFrom(JSONArray(json))

    /** Secret part of a locked (public) note: title and blocks. Older data was only the blocks array. */
    fun lockedPayload(note: Note): String =
        JSONObject().put("v", 2).put("title", note.title).put("blocks", blocksArray(note.blocks)).toString()

    /** Returns (title or null if the payload had none, blocks). */
    fun fromLockedPayload(json: String): Pair<String?, List<Block>> =
        if (json.trimStart().startsWith("[")) null to blocksFromJson(json)
        else JSONObject(json).let { it.optString("title") to blocksFrom(it.optJSONArray("blocks")) }

    /** Everything that is secret about a private note (the row only keeps id, dates, pin, reminder, picture ids). */
    fun vaultPayload(note: Note): String = JSONObject()
        .put("v", 2)
        .put("title", note.title)
        .put("blocks", blocksArray(note.blocks))
        .put("color", note.color)
        .apply { if (note.folder != null) put("folder", note.folder) }
        .toString()

    fun fromVaultPayload(json: String, base: Note): Note {
        val o = JSONObject(json)
        return base.copy(
            title = o.optString("title", ""),
            blocks = blocksFrom(o.optJSONArray("blocks")),
            color = o.optInt("color", 0),
            folder = if (o.has("folder")) o.getString("folder") else null,
        )
    }

    /** A whole note, for backups. */
    fun noteToJson(note: Note): JSONObject = JSONObject()
        .put("title", note.title)
        .put("blocks", blocksArray(note.blocks))
        .put("color", note.color)
        .put("pinned", note.pinned)
        .put("created", note.created)
        .put("updated", note.updated)
        .put("locked", note.locked)
        .apply {
            if (note.folder != null) put("folder", note.folder)
            if (note.reminder != null) put("reminder", note.reminder)
        }

    fun noteFromJson(o: JSONObject): Note {
        val blocks = blocksFrom(o.optJSONArray("blocks"))
        return Note(
            title = o.optString("title", ""),
            blocks = blocks,
            color = o.optInt("color", 0),
            pinned = o.optBoolean("pinned", false),
            folder = if (o.has("folder")) o.getString("folder") else null,
            created = o.optLong("created", System.currentTimeMillis()),
            updated = o.optLong("updated", System.currentTimeMillis()),
            locked = o.optBoolean("locked", false),
            reminder = if (o.has("reminder")) o.getLong("reminder") else null,
            imageIds = blocks.filterIsInstance<Block.Image>().map { it.id },
        )
    }
}
