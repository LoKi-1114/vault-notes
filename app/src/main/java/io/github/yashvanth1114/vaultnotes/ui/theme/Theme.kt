package io.github.yashvanth1114.vaultnotes.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import io.github.yashvanth1114.vaultnotes.data.NoteColors
import io.github.yashvanth1114.vaultnotes.data.Palette
import io.github.yashvanth1114.vaultnotes.data.ThemeMode

/** Whether the app is currently drawn dark (note colours pick their dark variant). */
val LocalDark = staticCompositionLocalOf { false }

private fun tone(seed: Int, lightness: Float, sat: Float = 1f, hueShift: Float = 0f): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed, hsl)
    hsl[0] = (hsl[0] + hueShift + 360f) % 360f
    hsl[1] = (hsl[1] * sat).coerceIn(0f, 1f)
    hsl[2] = lightness
    return Color(ColorUtils.HSLToColor(hsl))
}

/** A full Material colour scheme from one accent colour. */
fun schemeFromSeed(seedArgb: Int, dark: Boolean): ColorScheme {
    val s = seedArgb
    return if (!dark) lightColorScheme(
        primary = tone(s, .40f), onPrimary = Color.White,
        primaryContainer = tone(s, .90f), onPrimaryContainer = tone(s, .14f),
        secondary = tone(s, .38f, .35f), onSecondary = Color.White,
        secondaryContainer = tone(s, .90f, .45f), onSecondaryContainer = tone(s, .14f, .4f),
        tertiary = tone(s, .40f, .8f, 60f), onTertiary = Color.White,
        tertiaryContainer = tone(s, .90f, .8f, 60f), onTertiaryContainer = tone(s, .14f, .8f, 60f),
        background = tone(s, .985f, .35f), onBackground = tone(s, .10f, .12f),
        surface = tone(s, .985f, .35f), onSurface = tone(s, .10f, .12f),
        surfaceVariant = tone(s, .91f, .18f), onSurfaceVariant = tone(s, .30f, .12f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = tone(s, .965f, .3f),
        surfaceContainer = tone(s, .95f, .3f),
        surfaceContainerHigh = tone(s, .935f, .3f),
        surfaceContainerHighest = tone(s, .915f, .3f),
        outline = tone(s, .50f, .1f), outlineVariant = tone(s, .82f, .12f),
    ) else darkColorScheme(
        primary = tone(s, .78f), onPrimary = tone(s, .18f),
        primaryContainer = tone(s, .30f), onPrimaryContainer = tone(s, .90f),
        secondary = tone(s, .78f, .35f), onSecondary = tone(s, .18f, .35f),
        secondaryContainer = tone(s, .28f, .35f), onSecondaryContainer = tone(s, .90f, .35f),
        tertiary = tone(s, .78f, .8f, 60f), onTertiary = tone(s, .18f, .8f, 60f),
        tertiaryContainer = tone(s, .30f, .8f, 60f), onTertiaryContainer = tone(s, .90f, .8f, 60f),
        background = tone(s, .075f, .2f), onBackground = tone(s, .90f, .1f),
        surface = tone(s, .075f, .2f), onSurface = tone(s, .90f, .1f),
        surfaceVariant = tone(s, .26f, .15f), onSurfaceVariant = tone(s, .80f, .12f),
        surfaceContainerLowest = tone(s, .05f, .2f),
        surfaceContainerLow = tone(s, .10f, .2f),
        surfaceContainer = tone(s, .12f, .2f),
        surfaceContainerHigh = tone(s, .15f, .2f),
        surfaceContainerHighest = tone(s, .19f, .2f),
        outline = tone(s, .58f, .1f), outlineVariant = tone(s, .30f, .1f),
    )
}

private fun ColorScheme.pureBlack() = copy(
    background = Color.Black, surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0C),
    surfaceContainer = Color(0xFF111113),
    surfaceContainerHigh = Color(0xFF17171A),
    surfaceContainerHighest = Color(0xFF1E1E22),
)

@Composable
fun VaultTheme(mode: ThemeMode, palette: Palette, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val ctx = LocalContext.current
    var scheme = if (palette == Palette.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else {
        schemeFromSeed(palette.seed.toInt(), dark)
    }
    if (dark) scheme = scheme.pureBlack() // every dark theme is OLED black, also when following the system

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            window.decorView.setBackgroundColor(scheme.background.toArgb())
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalDark provides dark) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Background of a note card/editor for colour [index]. */
@Composable
fun noteBackground(index: Int): Color {
    if (index == 0) return MaterialTheme.colorScheme.surfaceContainerLow
    val e = NoteColors.get(index)
    return Color(if (LocalDark.current) e.dark else e.light)
}

/** The swatch shown in colour pickers. */
@Composable
fun noteSwatch(index: Int): Color {
    if (index == 0) return MaterialTheme.colorScheme.surface
    val e = NoteColors.get(index)
    return Color(if (LocalDark.current) e.dark else e.light)
}
