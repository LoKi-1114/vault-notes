package io.github.yashvanth1114.vaultnotes.data

import org.json.JSONArray
import org.json.JSONObject

/** JSON forms of note content: blocks for the public database, whole notes inside the encrypted vault. */
object NoteCodec {

    fun blocksToJson(blocks: List<Block>): String {
        val arr = JSONArray()
        for (b in blocks) {
            val o = JSONObject()
            when (b) {
                is Block.Text -> o.put("t", "x").put("s", b.text)
                is Block.Check -> o.put("t", "c").put("s", b.text).put("d", b.done)
            }
            arr.put(o)
        }
        return arr.toString()
    }

    fun blocksFromJson(json: String?): List<Block> {
        if (json.isNullOrEmpty()) return listOf(Block.Text(""))
        val arr = JSONArray(json)
        val out = ArrayList<Block>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val s = o.optString("s", "")
            out += if (o.optString("t") == "c") Block.Check(s, o.optBoolean("d", false)) else Block.Text(s)
        }
        return out.ifEmpty { listOf(Block.Text("")) }
    }

    /** Everything that is secret about a private note (the row only keeps id, dates and pin). */
    fun vaultPayload(note: Note): String = JSONObject()
        .put("v", 1)
        .put("title", note.title)
        .put("blocks", JSONArray(blocksToJson(note.blocks)))
        .put("color", note.color)
        .toString()

    fun fromVaultPayload(json: String, base: Note): Note {
        val o = JSONObject(json)
        return base.copy(
            title = o.optString("title", ""),
            blocks = blocksFromJson(o.optJSONArray("blocks")?.toString()),
            color = o.optInt("color", 0),
        )
    }
}
