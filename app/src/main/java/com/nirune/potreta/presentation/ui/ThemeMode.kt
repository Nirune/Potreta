package com.nirune.potreta.presentation.ui

import android.content.Context

/** App wide light or dark choice. AUTO ("Sistem") follows the system setting. */
enum class ThemeMode(val label: String) {
    AUTO("Sistem"),
    LIGHT("Terang"),
    DARK("Gelap");

    companion object {
        private const val PREFS = "app_settings"
        private const val KEY_THEME = "theme_mode"

        fun fromName(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: AUTO

        fun load(context: Context): ThemeMode = fromName(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_THEME, null)
        )

        fun save(context: Context, mode: ThemeMode) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_THEME, mode.name).apply()
        }
    }
}
