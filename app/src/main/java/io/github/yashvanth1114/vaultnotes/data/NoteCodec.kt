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
                    if (b.spans.isNotEmpty()) o.put("m", spansArray(b.spans))
                }
                is Block.Check -> {
                    o.put("t", "c").put("s", b.text).put("d", b.done)
                    if (b.links.isNotEmpty()) o.put("m", spansArray(b.links))
                }
                is Block.Wheel -> {
                    o.put("t", "w")
                    if (b.items != null) o.put("e", JSONArray().apply { b.items.forEach { put(it) } })
                    if (b.once) o.put("o", true)
                    if (b.picked.isNotEmpty()) o.put("p", JSONArray().apply { b.picked.forEach { put(it) } })
                }
                is Block.Image -> {
                    o.put("t", "i").put("id", b.id).put("w", b.width).put("h", b.height)
                    if (b.sketch != null) o.put("k", b.sketch)
                }
            }
            arr.put(o)
        }
        return arr
    }

    private fun spansArray(spans: List<Span>) = JSONArray().apply {
        spans.forEach { sp ->
            put(JSONArray().put(sp.start).put(sp.end).put(sp.style.code).apply { linkCode(sp)?.let { put(it) } })
        }
    }

    /** Where a link leads, as text: the numbers of a note, or "w" + a web address or name. Null for other styles. */
    fun linkCode(sp: Span): String? = sp.ref?.encode() ?: sp.web?.let { "w$it" }

    /** The link [code] (see [linkCode]) on [start, end), or null when it can't be read. */
    fun linkFrom(start: Int, end: Int, code: String): Span? =
        if (code.startsWith("w")) Span(start, end, Style.LINK, web = code.drop(1)).takeIf { code.length > 1 }
        else NoteRef.decode(code)?.let { Span(start, end, Style.LINK, it) }

    private fun spansFrom(m: JSONArray?, length: Int): List<Span> {
        if (m == null) return emptyList()
        val spans = (0 until m.length()).mapNotNull { j ->
            val a = m.getJSONArray(j)
            val style = Style.of(a.getString(2)) ?: return@mapNotNull null
            if (style == Style.LINK) linkFrom(a.getInt(0), a.getInt(1), a.optString(3)) else Span(a.getInt(0), a.getInt(1), style)
        }
        return SpanOps.clean(spans, length)
    }

    fun blocksToJson(blocks: List<Block>): String = blocksArray(blocks).toString()

    fun blocksFrom(arr: JSONArray?): List<Block> {
        if (arr == null) return listOf(Block.Text(""))
        val out = ArrayList<Block>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val s = o.optString("s", "")
            out += when (o.optString("t")) {
                "c" -> Block.Check(s, o.optBoolean("d", false), SpanOps.links(spansFrom(o.optJSONArray("m"), s.length)))
                "w" -> Block.Wheel(
                    o.optJSONArray("e")?.let { e -> (0 until e.length()).map { e.getString(it) } },
                    o.optBoolean("o"), o.optJSONArray("p")?.let { e -> (0 until e.length()).map { e.getString(it) } }.orEmpty(),
                )
                "i" -> Block.Image(o.getString("id"), o.optInt("w"), o.optInt("h"), o.optString("k").ifEmpty { null })
                else -> Block.Text(s, spansFrom(o.optJSONArray("m"), s.length))
            }
        }
        return out.ifEmpty { listOf(Block.Text("")) }
    }

    fun blocksFromJson(json: String?): List<Block> =
        if (json.isNullOrEmpty()) listOf(Block.Text("")) else blocksFrom(JSONArray(json))

    /** Secret part of a locked (public) note: title and blocks. Older data was only the blocks array. */
    fun lockedPayload(note: Note): String =
        JSONObject().put("v", 2).put("title", note.title).put("blocks", blocksArray(note.blocks)).put("site", note.site).put("sections", note.sections).toString()

    /** Returns (title or null if the payload had none, blocks, what its names open). */
    fun fromLockedPayload(json: String): Locked =
        if (json.trimStart().startsWith("[")) Locked(null, blocksFromJson(json), null, false)
        else JSONObject(json).let { Locked(it.optString("title"), blocksFrom(it.optJSONArray("blocks")), siteFrom(it), it.optBoolean("sections")) }

    data class Locked(val title: String?, val blocks: List<Block>, val site: String?, val sections: Boolean)

    private fun siteFrom(o: JSONObject): String? = o.optString("site").ifEmpty { null }

    /** Everything that is secret about a private note (the row only keeps id, dates, pin, reminder, picture ids). */
    fun vaultPayload(note: Note): String = JSONObject()
        .put("v", 2)
        .put("title", note.title)
        .put("blocks", blocksArray(note.blocks))
        .put("color", note.color)
        .put("site", note.site)
        .put("sections", note.sections)
        .apply { if (note.folder != null) put("folder", note.folder) }
        .toString()

    fun fromVaultPayload(json: String, base: Note): Note {
        val o = JSONObject(json)
        return base.copy(
            title = o.optString("title", ""),
            blocks = blocksFrom(o.optJSONArray("blocks")),
            color = o.optInt("color", 0),
            folder = if (o.has("folder")) o.getString("folder") else null,
            site = siteFrom(o),
            sections = o.optBoolean("sections"),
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
        .put("site", note.site)
        .put("sections", note.sections)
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
            site = siteFrom(o),
            sections = o.optBoolean("sections"),
        )
    }
}
