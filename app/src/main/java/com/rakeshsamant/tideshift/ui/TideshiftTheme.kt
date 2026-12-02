package com.rakeshsamant.tideshift.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.rakeshsamant.tideshift.game.TideColor

@Immutable
class TidePalette(
    val bg: Color,
    val bgDeep: Color,
    val panel: Color,
    val ink: Color,
    val inkDim: Color,
    val line: Color,
    val cell: Color,
    val cellLine: Color,
    val accent: Color,
    val onAccent: Color,
    val teal: Color,
    val coral: Color,
    val gold: Color,
    val violet: Color,
    val ok: Color,
    val bad: Color,
) {
    fun color(c: TideColor): Color = when (c) {
        TideColor.TEAL -> teal
        TideColor.CORAL -> coral
        TideColor.GOLD -> gold
        TideColor.VIOLET -> violet
    }
}

val LightPalette = TidePalette(
    bg = Color(0xFFEEF6F5), bgDeep = Color(0xFFDCEBE9), panel = Color(0xFFFFFFFF),
    ink = Color(0xFF0F3B3A), inkDim = Color(0xFF5C8481), line = Color(0xFFC3DDDA),
    cell = Color(0xFFF7FBFA), cellLine = Color(0xFFD7E9E6), accent = Color(0xFF0F8B8C),
    onAccent = Color(0xFFFFFFFF),
    teal = Color(0xFF0EA5A0), coral = Color(0xFFF0675F), gold = Color(0xFFE8A53D), violet = Color(0xFF8B6FD8),
    ok = Color(0xFF2E9E6C), bad = Color(0xFFD4584F),
)

val DarkPalette = TidePalette(
    bg = Color(0xFF071D22), bgDeep = Color(0xFF051619), panel = Color(0xFF0E2E34),
    ink = Color(0xFFEAF6F4), inkDim = Color(0xFF86B2AE), line = Color(0xFF164048),
    cell = Color(0xFF0B262B), cellLine = Color(0xFF163840), accent = Color(0xFF3FD8C9),
    onAccent = Color(0xFF06201F),
    teal = Color(0xFF2DD4BF), coral = Color(0xFFFB7185), gold = Color(0xFFFBBF43), violet = Color(0xFFA78BFA),
    ok = Color(0xFF4ADE9B), bad = Color(0xFFF08A84),
)

val LocalTidePalette = staticCompositionLocalOf { LightPalette }

@Composable
fun TideshiftTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.ink,
            surface = p.panel, onSurface = p.ink,
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.ink,
            surface = p.panel, onSurface = p.ink,
        )
    }
    CompositionLocalProvider(LocalTidePalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
