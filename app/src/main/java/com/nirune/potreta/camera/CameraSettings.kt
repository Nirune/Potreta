package com.nirune.potreta.camera

import android.content.Context

/** Selectable capture aspect ratios. Persistence survives app restarts. */
enum class CameraRatio(val label: String, val width: Int, val height: Int) {
    R1_1("1:1", 1, 1),
    R3_4("3:4", 3, 4),
    R9_16("9:16", 9, 16),
    FULL("Full", 0, 0);

    val isFull: Boolean get() = this == FULL

    companion object {
        const val PREFS = "camera_settings"
        const val KEY_RATIO = "ratio"

        fun fromLabel(value: String?): CameraRatio = entries.firstOrNull { it.label == value }
            ?: R3_4

        fun load(context: Context): CameraRatio {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return fromLabel(prefs.getString(KEY_RATIO, null))
        }

        fun save(context: Context, ratio: CameraRatio) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_RATIO, ratio.label).apply()
        }
    }
}
