package io.github.yashvanth1114.vaultnotes.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Follow system"),
    LIGHT("Light"),
    /** Dark is pure black (OLED): black backgrounds save battery and look best on the phone's screen. */
    DARK("Dark (pure black)"),
}

/** Accent colour sets. WALLPAPER = Material You colours from the wallpaper. */
enum class Palette(val label: String, val seed: Long) {
    WALLPAPER("Wallpaper", 0xFF4F6BD8),
    OCEAN("Ocean", 0xFF1E6FD9),
    TEAL("Teal", 0xFF00897B),
    FOREST("Forest", 0xFF2E7D32),
    AMBER("Amber", 0xFFC77700),
    SUNSET("Sunset", 0xFFE0531F),
    ROSE("Rose", 0xFFD81B60),
    LAVENDER("Lavender", 0xFF7E57C2),
    GRAPHITE("Graphite", 0xFF546E7A),
}

data class Prefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val palette: Palette = Palette.WALLPAPER,
    val grid: Boolean = true,
    val sort: SortOrder = SortOrder.EDITED,
    /** Sort order of private notes (own setting; starts as the normal notes' order). */
    val vaultSort: SortOrder = SortOrder.EDITED,
    /** Seconds the app may be in the background before private notes / an open locked note close. */
    val autoLockSeconds: Int = 30,
    /** Locked notes show "Locked note" in the list; their titles are encrypted too. */
    val hideLockedTitles: Boolean = false,
    /** Package of the browser web links open in; null = the phone's default. */
    val browser: String? = null,
    /** Open them in a private (incognito) window of [browser]. */
    val privateTabs: Boolean = false,
    /** The browser that opened a private page in a normal window last time: ask before the next one. */
    val privateRefused: String? = null,
)

class Settings(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val prefs: StateFlow<Prefs> = state.asStateFlow()

    private fun read(): Prefs {
        val sort = enumOr(sp.getString("sort", null), SortOrder.EDITED)
        return Prefs(
        theme = enumOr(sp.getString("theme", null)?.let { if (it == "BLACK") "DARK" else it }, ThemeMode.SYSTEM),
        palette = enumOr(sp.getString("palette", null), Palette.WALLPAPER),
        grid = sp.getBoolean("grid", true),
        sort = sort,
        // Installs from before 0.2.2 had one shared order: private notes start with it.
        vaultSort = enumOr(sp.getString("vaultSort", null), sort),
        autoLockSeconds = sp.getInt("autoLock", 30),
        hideLockedTitles = sp.getBoolean("hideLockedTitles", false),
        browser = sp.getString("browser", null),
        privateTabs = sp.getBoolean("privateTabs", false),
        privateRefused = sp.getString("privateRefused", null),
        )
    }

    fun update(change: (Prefs) -> Prefs) {
        val p = change(state.value)
        sp.edit()
            .putString("theme", p.theme.name)
            .putString("palette", p.palette.name)
            .putBoolean("grid", p.grid)
            .putString("sort", p.sort.name)
            .putString("vaultSort", p.vaultSort.name)
            .putInt("autoLock", p.autoLockSeconds)
            .putBoolean("hideLockedTitles", p.hideLockedTitles)
            .putString("browser", p.browser)
            .putBoolean("privateTabs", p.privateTabs)
            .putString("privateRefused", p.privateRefused)
            .apply()
        state.value = p
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
