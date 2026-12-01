package com.nirune.potreta.stamp

import android.content.Context

/** Visual style of the stamp. One choice applies to camera and gallery modes. */
enum class StampTemplate(val label: String) {
    LIQUID_GLASS("Liquid Glass"),
    PURE_GLASS("Pure Glass"),
    EDITORIAL("Editorial"),
    CLASSIC_GREEN("Classic Green"),
    HUD("HUD"),
    MINIMAL_CORNER("Minimal Corner"),
    VHS("VHS"),
    KLASIK("Klasik");

    companion object {
        const val PREFS = "stamp_settings"
        const val KEY_TEMPLATE = "template"
        const val KEY_WATERMARK = "watermark"

        fun fromName(value: String?): StampTemplate =
            entries.firstOrNull { it.name == value } ?: KLASIK

        fun load(context: Context): StampTemplate =
            fromName(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TEMPLATE, null))

        fun loadWatermark(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_WATERMARK, false)

        fun saveWatermark(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_WATERMARK, enabled).apply()
        }

        fun save(context: Context, template: StampTemplate) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_TEMPLATE, template.name).apply()
        }
    }
}
