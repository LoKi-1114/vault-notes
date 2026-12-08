package io.github.yashvanth1114.vaultnotes.data

/** Note background colours: index 0 is "no colour" (the theme's card colour). */
object NoteColors {
    class Entry(val name: String, val light: Int, val dark: Int)

    val all = listOf(
        Entry("Default", 0xFFFFFFFF.toInt(), 0xFF2B2930.toInt()),
        Entry("Lemon", 0xFFFFF3B8.toInt(), 0xFF4A4220.toInt()),
        Entry("Peach", 0xFFFFDDC2.toInt(), 0xFF4D3420.toInt()),
        Entry("Coral", 0xFFFFD3D0.toInt(), 0xFF4D2626.toInt()),
        Entry("Blush", 0xFFFADCEF.toInt(), 0xFF4A2640.toInt()),
        Entry("Lilac", 0xFFE6DCFF.toInt(), 0xFF352B4D.toInt()),
        Entry("Sky", 0xFFD3E5FF.toInt(), 0xFF22344D.toInt()),
        Entry("Mint", 0xFFCCF0E8.toInt(), 0xFF1F403B.toInt()),
        Entry("Sage", 0xFFDCF2CF.toInt(), 0xFF2A4024.toInt()),
        Entry("Stone", 0xFFE7E3DE.toInt(), 0xFF3A3835.toInt()),
    )

    fun get(index: Int): Entry = all.getOrElse(index) { all[0] }
}
