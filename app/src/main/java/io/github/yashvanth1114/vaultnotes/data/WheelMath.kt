package io.github.yashvanth1114.vaultnotes.data

import kotlin.math.ceil

/**
 * The random picker. Few short names go on a wheel; many or long ones on a reel ([strip]), where each is readable.
 * The wheel: slice 0 starts at the top and the others follow clockwise; the wheel turns clockwise by
 * an angle in degrees, and the pointer is at the top. Pure functions (unit-tested).
 */
object WheelMath {

    /** Whether [entries] are readable on a wheel. */
    fun fitsWheel(entries: List<String>): Boolean = entries.size <= 20 && entries.all { it.length <= 30 }

    /**
     * Names of [all] that [picked] doesn't have yet (case, accents and punctuation don't matter). "Virat Kohli (Cricketer)"
     * and "Virat Kohli" are the same one; "Pizza (small)" and "Pizza (large)" aren't.
     */
    fun <T> left(all: List<T>, picked: List<String>, name: (T) -> String): List<T> {
        if (picked.isEmpty()) return all
        fun key(s: String) = Search.fold(s).text.trim()
        fun bare(s: String) = NameLists.shortName(s)?.let(::key)?.ifEmpty { null }
        val gone = picked.mapTo(HashSet(), ::key)
        val goneBare = picked.mapNotNullTo(HashSet(), ::bare)
        return all.filter { name(it).let { n -> key(n) !in gone && key(n) !in goneBare && bare(n) !in gone } }
    }

    /**
     * What rolls past on the reel (indexes of the [n] entries): it starts with the rows that are on screen ([shown]), goes
     * on with random ones and ends with [winner] and [after] more rows below it. The same name never comes twice in a row.
     */
    fun strip(shown: List<Int>, winner: Int, n: Int, rows: Int, after: Int, next: (Int) -> Int): List<Int> {
        val out = ArrayList(shown)
        fun add(vararg not: Int) {
            var i = next(n)
            while (i in not && n > not.distinct().size) i = (i + 1) % n
            out += i
        }
        repeat(rows) { r -> if (r == rows - 1) add(out.last(), winner) else add(out.last()) }
        out += winner
        repeat(after) { add(out.last()) }
        return out
    }

    /** The slice under the pointer when the wheel of [n] slices is turned by [angle]. */
    fun sliceAt(angle: Float, n: Int): Int {
        val back = ((-angle % 360f) + 360f) % 360f
        return (back / (360f / n)).toInt().coerceIn(0, n - 1)
    }

    /**
     * The angle to turn to from [from] so that slice [index] stops under the pointer after at least [turns] full
     * turns. [offset] (-0.4..0.4) is how far from the middle of the slice it stops.
     */
    fun stopAngle(from: Float, index: Int, n: Int, turns: Int, offset: Float): Float {
        val rest = -(index + 0.5f + offset) * (360f / n)
        val least = from + turns * 360f
        return rest + ceil((least - rest) / 360f) * 360f
    }
}
