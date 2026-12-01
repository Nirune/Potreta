package com.nirune.potreta.camera

import android.content.Context
import com.nirune.potreta.R

/**
 * Selectable capture aspect ratios. [storageKey] is the value kept in preferences
 * and is never shown, [labelRes] is the label on screen.
 */
enum class CameraRatio(
    val storageKey: String,
    val labelRes: Int,
    val width: Int,
    val height: Int
) {
    R1_1("1:1", R.string.camera_ratio_1_1, 1, 1),
    R3_4("3:4", R.string.camera_ratio_3_4, 3, 4),
    R9_16("9:16", R.string.camera_ratio_9_16, 9, 16),
    FULL("Full", R.string.camera_ratio_full, 0, 0);

    val isFull: Boolean get() = this == FULL

    companion object {
        const val PREFS = "camera_settings"
        const val KEY_RATIO = "ratio"

        fun fromStoredKey(value: String?): CameraRatio =
            entries.firstOrNull { it.storageKey == value } ?: R3_4

        fun load(context: Context): CameraRatio {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return fromStoredKey(prefs.getString(KEY_RATIO, null))
        }

        fun save(context: Context, ratio: CameraRatio) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_RATIO, ratio.storageKey).apply()
        }
    }
}
