package io.github.yashvanth1114.vaultnotes.data

import kotlin.math.ceil

/**
 * The random picker's wheel: slice 0 starts at the top and the others follow clockwise; the wheel turns clockwise by
 * an angle in degrees, and the pointer is at the top. Pure functions (unit-tested).
 */
object WheelMath {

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
