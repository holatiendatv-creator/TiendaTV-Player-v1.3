package com.tiendatv.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class TiendaGlassColors(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasBottom: Color,
    val ambientGlowA: Color,
    val ambientGlowB: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassRail: Color,
    val glassBorder: Color,
    val focusRing: Color,
    val accent: Color,
    val accentLight: Color,
    val accentSoft: Color,
    val badgeGold: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val pillBackground: Color,
    val danger: Color,
    val success: Color
)

@Immutable
data class AppThemePreset(
    val id: String,
    val label: String,
    val isDark: Boolean,
    val dotColor: Color,
    val palette: TiendaGlassColors
)

private fun buildLightPalette(
    accent: Color,
    accentLight: Color,
    canvasTop: Color,
    canvasBottom: Color,
    glowA: Color,
    glowB: Color
) = TiendaGlassColors(
    isDark = false,
    canvasTop = canvasTop,
    canvasBottom = canvasBottom,
    ambientGlowA = glowA,
    ambientGlowB = glowB,
    glassSurface = Color(0xD9FFFFFF),
    glassSurfaceElevated = Color(0xF5FFFFFF),
    glassRail = Color(0xEBF8F7F5),
    glassBorder = Color(0x1F1E1B18),
    focusRing = accent,
    accent = accent,
    accentLight = accentLight,
    accentSoft = accent.copy(alpha = 0.14f),
    badgeGold = Color(0xFFC27803),
    textPrimary = Color(0xFF171615),
    textSecondary = Color(0xFF635B55),
    pillBackground = Color(0xE0FFFFFF),
    danger = Color(0xFFDC2626),
    success = Color(0xFF15803D)
)

private fun buildDarkPalette(
    accent: Color,
    accentLight: Color,
    canvasTop: Color,
    canvasBottom: Color,
    surface: Color,
    surfaceElevated: Color,
    rail: Color
) = TiendaGlassColors(
    isDark = true,
    canvasTop = canvasTop,
    canvasBottom = canvasBottom,
    ambientGlowA = accent.copy(alpha = 0.09f),
    ambientGlowB = accentLight.copy(alpha = 0.06f),
    glassSurface = surface,
    glassSurfaceElevated = surfaceElevated,
    glassRail = rail,
    glassBorder = Color(0x1EFFFFFF),
    focusRing = accent,
    accent = accent,
    accentLight = accentLight,
    accentSoft = accent.copy(alpha = 0.20f),
    badgeGold = Color(0xFFF5B041),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF9CA3AF),
    pillBackground = Color(0xD912141B),
    danger = Color(0xFFF87171),
    success = Color(0xFF4ADE80)
)

/**
 * Default Dark Cinema Mode (Noche): pure OLED black (#000000) + TiendaTV orange-coral (#FF5A1F).
 */
val DarkCinemaPalette = TiendaGlassColors(
    isDark = true,
    canvasTop = Color(0xFF000000),
    canvasBottom = Color(0xFF000000),
    ambientGlowA = Color(0x0EFF5A1F),
    ambientGlowB = Color(0x0AF5B041),
    glassSurface = Color(0xD90A0A0D),
    glassSurfaceElevated = Color(0xEB0F1014),
    glassRail = Color(0xFF000000),
    glassBorder = Color(0x1AFFFFFF),
    focusRing = Color(0xFFFF5A1F),
    accent = Color(0xFFFF5A1F),
    accentLight = Color(0xFFFF7A45),
    accentSoft = Color(0x2EFF5A1F),
    badgeGold = Color(0xFFF5B041),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF9CA3AF),
    pillBackground = Color(0xD9101116),
    danger = Color(0xFFF87171),
    success = Color(0xFF4ADE80)
)

val LightGlassPalette = buildLightPalette(
    accent = Color(0xFFE84D16),
    accentLight = Color(0xFFFF6E3B),
    canvasTop = Color(0xFFFAF7F2),
    canvasBottom = Color(0xFFF1EAE0),
    glowA = Color(0x22FF5A1F),
    glowB = Color(0x20F5B041)
)

val LightThemePresets: List<AppThemePreset> = listOf(
    AppThemePreset("aurora", "Aurora", false, Color(0xFF2563EB), buildLightPalette(Color(0xFF2563EB), Color(0xFF60A5FA), Color(0xFFF4F8FF), Color(0xFFE8F0FE), Color(0x222563EB), Color(0x1A38BDF8))),
    AppThemePreset("esmeralda", "Esmeralda", false, Color(0xFF10B981), buildLightPalette(Color(0xFF059669), Color(0xFF34D399), Color(0xFFF2FBF7), Color(0xFFE3F6EE), Color(0x2010B981), Color(0x1834D399))),
    AppThemePreset("atardecer", "Atardecer", false, Color(0xFFFF5A1F), LightGlassPalette),
    AppThemePreset("sakura", "Sakura", false, Color(0xFFEC4899), buildLightPalette(Color(0xFFDB2777), Color(0xFFF472B6), Color(0xFFFFF5F9), Color(0xFFFCE7F3), Color(0x22EC4899), Color(0x18F472B6))),
    AppThemePreset("artico", "Ártico", false, Color(0xFF06B6D4), buildLightPalette(Color(0xFF0891B2), Color(0xFF22D3EE), Color(0xFFF2FBFE), Color(0xFFE0F4FA), Color(0x2006B6D4), Color(0x1838BDF8))),
    AppThemePreset("cafe", "Café", false, Color(0xFFB45309), buildLightPalette(Color(0xFFB45309), Color(0xFFD97706), Color(0xFFFAF6F0), Color(0xFFF0E6D8), Color(0x20B45309), Color(0x18D97706))),
    AppThemePreset("lavanda", "Lavanda", false, Color(0xFF8B5CF6), buildLightPalette(Color(0xFF7C3AED), Color(0xFFA78BFA), Color(0xFFF7F5FF), Color(0xFFEDE9FE), Color(0x208B5CF6), Color(0x18C084FC))),
    AppThemePreset("menta", "Menta", false, Color(0xFF14B8A6), buildLightPalette(Color(0xFF0D9488), Color(0xFF2DD4BF), Color(0xFFF2FCFA), Color(0xFFE0F7F4), Color(0x2014B8A6), Color(0x182DD4BF)))
)

val DarkThemePresets: List<AppThemePreset> = listOf(
    AppThemePreset("noche", "Noche", true, Color(0xFFFF5A1F), DarkCinemaPalette),
    AppThemePreset("carbon", "Carbón", true, Color(0xFFA855F7), buildDarkPalette(Color(0xFFA855F7), Color(0xFFC084FC), Color(0xFF0B0B10), Color(0xFF14121E), Color(0xD916141F), Color(0xEB1E1B2B), Color(0xFF0D0C14))),
    AppThemePreset("medianoche", "Medianoche", true, Color(0xFF38BDF8), buildDarkPalette(Color(0xFF38BDF8), Color(0xFF7DD3FC), Color(0xFF050A14), Color(0xFF0A1426), Color(0xD90E1726), Color(0xEB142136), Color(0xFF070D19))),
    AppThemePreset("neon", "Neón", true, Color(0xFFF43F5E), buildDarkPalette(Color(0xFFF43F5E), Color(0xFFFB7185), Color(0xFF0A060E), Color(0xFF180A1C), Color(0xD91A101E), Color(0xEB26152B), Color(0xFF0E0812))),
    AppThemePreset("matrix", "Matrix", true, Color(0xFF22C55E), buildDarkPalette(Color(0xFF22C55E), Color(0xFF4ADE80), Color(0xFF040B06), Color(0xFF08170D), Color(0xD90C1910), Color(0xEB122417), Color(0xFF050D08))),
    AppThemePreset("vino", "Vino", true, Color(0xFFE11D48), buildDarkPalette(Color(0xFFE11D48), Color(0xFFFF7A45), Color(0xFF14070B), Color(0xFF240E13), Color(0xD9241216), Color(0xEB2F181D), Color(0xFF180A0E))),
    AppThemePreset("abismo", "Abismo", true, Color(0xFF0EA5E9), buildDarkPalette(Color(0xFF0EA5E9), Color(0xFF38BDF8), Color(0xFF040B10), Color(0xFF071924), Color(0xD90B1A24), Color(0xEB102432), Color(0xFF050E15))),
    AppThemePreset("cobre", "Cobre", true, Color(0xFFF59E0B), buildDarkPalette(Color(0xFFF59E0B), Color(0xFFFBBF24), Color(0xFF0E0A06), Color(0xFF1C140B), Color(0xD91D160E), Color(0xEB281E13), Color(0xFF110C07)))
)

val AllThemePresets: List<AppThemePreset> = DarkThemePresets + LightThemePresets

fun themePresetForId(id: String, fallbackDark: Boolean = true): AppThemePreset {
    val found = AllThemePresets.firstOrNull { it.id.equals(id, ignoreCase = true) }
    if (found != null) return found
    return if (fallbackDark) DarkThemePresets.first() else LightThemePresets[2]
}

val LocalTiendaColors = staticCompositionLocalOf { DarkCinemaPalette }

@Composable
fun TiendaTvTheme(
    darkCinemaMode: Boolean = true,
    themeId: String = if (darkCinemaMode) "noche" else "atardecer",
    content: @Composable () -> Unit
) {
    val preset = themePresetForId(themeId, fallbackDark = darkCinemaMode)
    val palette = preset.palette
    val materialScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.canvasTop,
            surface = palette.glassSurface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.canvasTop,
            surface = palette.glassSurface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalTiendaColors provides palette) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content
        )
    }
}
