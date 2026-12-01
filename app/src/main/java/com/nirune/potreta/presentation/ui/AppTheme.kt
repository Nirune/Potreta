package com.nirune.potreta.presentation.ui

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Palette choice for the whole app. Stamp templates keep their own fixed colours. */
enum class AppTheme(val label: String) {
    POTRETA("Potreta"),
    CATETAN("Catetan"),
    CATPPUCCIN("Catppuccin"),
    TOKYO_NIGHT("Tokyo Night"),
    ROSE_PINE("Rosé Pine"),
    GRUVBOX("Gruvbox"),
    KANAGAWA("Kanagawa"),
    ONE_DARK("One Dark"),
    AYU("Ayu");

    /** Colour scheme for the light or dark variant of this palette. */
    fun scheme(dark: Boolean): ColorScheme = when (this) {
        POTRETA -> if (dark) PotretaDark else PotretaLight
        CATETAN -> if (dark) {
            palette(true, 0xFF141218, 0xFF2B2930, 0xFFE6E0E9, 0xFFCAC4D0, 0xFFE8DEFF, 0xFFCBC2E8, 0xFFFFD27A, 0xFF938F99)
        } else {
            palette(false, 0xFFFEF7FF, 0xFFECE6F0, 0xFF1D1B20, 0xFF49454F, 0xFF6750A4, 0xFF625B71, 0xFF8A5A00, 0xFF79747E)
        }
        CATPPUCCIN -> if (dark) {
            palette(true, 0xFF1E1E2E, 0xFF313244, 0xFFCDD6F4, 0xFFA6ADC8, 0xFFCBA6F7, 0xFF89B4FA, 0xFFF9E2AF, 0xFF6C7086)
        } else {
            palette(false, 0xFFEFF1F5, 0xFFCCD0DA, 0xFF4C4F69, 0xFF6C6F85, 0xFF8839EF, 0xFF1E66F5, 0xFFDF8E1D, 0xFF9CA0B0)
        }
        TOKYO_NIGHT -> if (dark) {
            palette(true, 0xFF1A1B26, 0xFF292E42, 0xFFC0CAF5, 0xFF9AA5CE, 0xFF7AA2F7, 0xFFBB9AF7, 0xFFE0AF68, 0xFF565F89)
        } else {
            palette(false, 0xFFE1E2E7, 0xFFC4C8DA, 0xFF3760BF, 0xFF6172B0, 0xFF2E7DE9, 0xFF9854F1, 0xFF8C6C3E, 0xFF848CB5)
        }
        ROSE_PINE -> if (dark) {
            palette(true, 0xFF191724, 0xFF26233A, 0xFFE0DEF4, 0xFF908CAA, 0xFFC4A7E7, 0xFFEBBCBA, 0xFFF6C177, 0xFF6E6A86)
        } else {
            palette(false, 0xFFFAF4ED, 0xFFF2E9E1, 0xFF575279, 0xFF797593, 0xFF907AA9, 0xFFD7827E, 0xFFEA9D34, 0xFF9893A5)
        }
        GRUVBOX -> if (dark) {
            palette(true, 0xFF282828, 0xFF3C3836, 0xFFEBDBB2, 0xFFBDAE93, 0xFFFE8019, 0xFF83A598, 0xFFFABD2F, 0xFF928374)
        } else {
            palette(false, 0xFFFBF1C7, 0xFFEBDBB2, 0xFF3C3836, 0xFF665C54, 0xFFAF3A03, 0xFF427B58, 0xFFB57614, 0xFF928374)
        }
        KANAGAWA -> if (dark) {
            palette(true, 0xFF1F1F28, 0xFF2A2A37, 0xFFDCD7BA, 0xFFC8C093, 0xFF7E9CD8, 0xFF957FB8, 0xFFE6C384, 0xFF727169)
        } else {
            palette(false, 0xFFF2ECBC, 0xFFDCD5AC, 0xFF545464, 0xFF43436C, 0xFF4D699B, 0xFF624C83, 0xFF77713F, 0xFF8A8980)
        }
        ONE_DARK -> if (dark) {
            palette(true, 0xFF282C34, 0xFF353B45, 0xFFABB2BF, 0xFF8F96A3, 0xFF61AFEF, 0xFFC678DD, 0xFFE5C07B, 0xFF5C6370)
        } else {
            palette(false, 0xFFFAFAFA, 0xFFE5E5E6, 0xFF383A42, 0xFF696C77, 0xFF4078F2, 0xFFA626A4, 0xFFC18401, 0xFFA0A1A7)
        }
        AYU -> if (dark) {
            palette(true, 0xFF1F2430, 0xFF2D3446, 0xFFCCCAC2, 0xFF9AA0AD, 0xFFFFCC66, 0xFF73D0FF, 0xFFFFAD66, 0xFF707A8C)
        } else {
            palette(false, 0xFFFCFCFC, 0xFFECECEC, 0xFF5C6166, 0xFF828E9F, 0xFFFF9940, 0xFF399EE6, 0xFFFA8D3E, 0xFFABB0B6)
        }
    }

    companion object {
        private const val PREFS = "app_settings"
        private const val KEY_THEME = "app_theme"

        fun fromName(value: String?): AppTheme =
            entries.firstOrNull { it.name == value } ?: POTRETA

        fun load(context: Context): AppTheme = fromName(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_THEME, null)
        )

        fun save(context: Context, theme: AppTheme) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_THEME, theme.name).apply()
        }
    }
}

/** Builds a scheme from a handful of palette colours; containers are mixed from the background. */
private fun palette(
    dark: Boolean,
    bg: Long,
    card: Long,
    fg: Long,
    dim: Long,
    primary: Long,
    secondary: Long,
    tertiary: Long,
    outline: Long
): ColorScheme {
    val background = Color(bg)
    val foreground = Color(fg)
    val p = Color(primary)
    val s = Color(secondary)
    val t = Color(tertiary)
    val mix = if (dark) 0.28f else 0.18f
    fun on(accent: Color): Color =
        if (accent.luminance() > 0.5f) Color(0xFF1A1A1A) else Color.White
    return if (dark) {
        darkColorScheme(
            primary = p, onPrimary = on(p),
            primaryContainer = lerp(background, p, mix), onPrimaryContainer = foreground,
            secondary = s, onSecondary = on(s),
            secondaryContainer = lerp(background, s, mix), onSecondaryContainer = foreground,
            tertiary = t, onTertiary = on(t),
            background = background, onBackground = foreground,
            surface = background, onSurface = foreground,
            surfaceVariant = Color(card), onSurfaceVariant = Color(dim),
            outline = Color(outline)
        )
    } else {
        lightColorScheme(
            primary = p, onPrimary = on(p),
            primaryContainer = lerp(background, p, mix), onPrimaryContainer = foreground,
            secondary = s, onSecondary = on(s),
            secondaryContainer = lerp(background, s, mix), onSecondaryContainer = foreground,
            tertiary = t, onTertiary = on(t),
            background = background, onBackground = foreground,
            surface = background, onSurface = foreground,
            surfaceVariant = Color(card), onSurfaceVariant = Color(dim),
            outline = Color(outline)
        )
    }
}
